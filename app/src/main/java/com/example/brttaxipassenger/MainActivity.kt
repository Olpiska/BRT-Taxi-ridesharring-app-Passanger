package com.example.brttaxipassenger

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import com.example.brttaxipassenger.data.ApiService
import com.example.brttaxipassenger.data.AppDatabase
import com.example.brttaxipassenger.data.Driver
import com.example.brttaxipassenger.data.Trip
import com.example.brttaxipassenger.data.User
import com.example.brttaxipassenger.ui.theme.BRTTaxiPassengerTheme
import com.google.android.gms.location.*
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.MapsInitializer
import com.google.android.gms.maps.OnMapsSdkInitializedCallback
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val LyricBlue = Color(0xFF007BFF)

data class TaxiCategory(
    val id: String,
    val name: String,
    val multiplier: Double,
    val icon: String
)

val taxiCategories = listOf(
    TaxiCategory("standard", "Standard", 4.0, "🚗"),
    TaxiCategory("electric", "Electric", 5.0, "⚡"),
    TaxiCategory("comfort", "Comfort", 7.0, "✨"),
    TaxiCategory("van", "Van", 10.0, "🚐")
)

class MainActivity : ComponentActivity(), OnMapsSdkInitializedCallback {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            MapsInitializer.initialize(applicationContext, MapsInitializer.Renderer.LATEST, this)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        setContent {
            BRTTaxiPassengerTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    App()
                }
            }
        }
    }

    override fun onMapsSdkInitialized(renderer: MapsInitializer.Renderer) {}
}

@Composable
fun SplashScreen() {
    Box(
        modifier = Modifier.fillMaxSize().background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "BRT",
            style = MaterialTheme.typography.displayLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 120.sp
            ),
            color = LyricBlue
        )
    }
}

@Composable
fun App() {
    val context = LocalContext.current
    val db = remember { AppDatabase.getDatabase(context) }
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("user_prefs", Context.MODE_PRIVATE) }

    val baseUrl = remember { "http://172.20.10.4/" }
    val apiService = remember { ApiService.create(baseUrl) }

    var screen by remember { mutableStateOf("splash") }
    var currentUserPhone by remember { mutableStateOf("") }
    var currentUser by remember { mutableStateOf<User?>(null) }
    var globalBalance by remember { mutableIntStateOf(100) }
    var selectedTopUpAmount by remember { mutableIntStateOf(0) }
    var paymentMode by remember { mutableStateOf("Tokens") } // "Tokens" or "Cash"

    var currentOrigin by remember { mutableStateOf("") }
    var currentDestinationName by remember { mutableStateOf("") }
    var currentCost by remember { mutableIntStateOf(0) }
    var selectedDriver by remember { mutableStateOf<Driver?>(null) }
    var generatedOtp by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val lastPhone = prefs.getString("last_phone", "") ?: ""
        if (lastPhone.isNotEmpty()) {
            val user = withContext(Dispatchers.IO) {
                try { db.userDao().getUser(lastPhone) } catch (e: Exception) { null }
            }
            if (user != null) {
                currentUser = user
                currentUserPhone = user.phone
                globalBalance = user.balance
            }
        }
        delay(2000)
        screen = if (currentUser != null) "map" else "phone"
    }

    Crossfade(targetState = screen, animationSpec = tween(400), label = "ScreenTransition") { currentScreen ->
        when (currentScreen) {
            "splash" -> SplashScreen()
            "phone" -> PhoneScreen { phone ->
                currentUserPhone = phone
                generatedOtp = (1..6).map { (1..9).random() }.joinToString("")
                scope.launch {
                    try {
                        val user = withContext(Dispatchers.IO) { db.userDao().getUser(phone) }
                        if (user != null) {
                            currentUser = user
                            globalBalance = user.balance
                            screen = "otp_login"
                        } else {
                            screen = "otp_register"
                        }
                    } catch (e: Exception) { e.printStackTrace() }
                }
            }
            "otp_login" -> OtpScreen(generatedOtp) { screen = "map" }
            "otp_register" -> OtpScreen(generatedOtp) { screen = "profile" }
            "profile" -> ProfileScreen { name, surname, gender ->
                val newUser = User(currentUserPhone, name, surname, gender)
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) { db.userDao().insertUser(newUser) }
                        currentUser = newUser
                        globalBalance = newUser.balance
                        prefs.edit { putString("last_phone", newUser.phone) }
                        apiService.syncUser(newUser)
                    } catch (e: Exception) { e.printStackTrace() }
                    screen = "map"
                }
            }
            "map" -> MapScreen(
                balance = globalBalance,
                paymentMode = paymentMode,
                apiService = apiService,
                onUpdateBalance = { newBalance ->
                    globalBalance = newBalance
                    currentUser?.let { user ->
                        scope.launch {
                            try {
                                val updatedUser = user.copy(balance = newBalance)
                                withContext(Dispatchers.IO) { db.userDao().insertUser(updatedUser) }
                                currentUser = updatedUser
                                apiService.syncUser(updatedUser)
                            } catch (e: Exception) { e.printStackTrace() }
                        }
                    }
                },
                onTopUp = { screen = "payment_method" },
                onStartRide = { origin, dest, cost ->
                    currentOrigin = origin
                    currentDestinationName = dest
                    currentCost = cost
                    screen = "searching"
                },
                onViewAccount = { screen = "account" }
            )
            "account" -> AccountScreen(
                onBack = { screen = "map" },
                onLogout = {
                    prefs.edit { clear() }
                    currentUser = null
                    currentUserPhone = ""
                    screen = "phone"
                }
            )
            "searching" -> SearchingDriverScreen(
                apiService = apiService,
                onDriverFound = { driver ->
                    selectedDriver = driver
                    screen = "ride_details"
                },
                onNoDriverFound = { screen = "map" }
            )
            "ride_details" -> RideDetailsScreen(
                driver = selectedDriver,
                userPhone = currentUserPhone,
                onFinished = {
                    scope.launch {
                        try {
                            val newTrip = Trip(
                                origin = currentOrigin,
                                destination = currentDestinationName,
                                cost = currentCost,
                                driverName = selectedDriver?.name,
                                carPlate = selectedDriver?.plate,
                                driverPhone = selectedDriver?.phone
                            )
                            withContext(Dispatchers.IO) { db.tripDao().insertTrip(newTrip) }
                            apiService.syncTrip(newTrip)
                        } catch (e: Exception) { e.printStackTrace() }
                        screen = "map"
                    }
                }
            )
            "payment_method" -> PaymentMethodScreen(
                onBlikSelected = { screen = "topup" },
                onCashSelected = {
                    paymentMode = "Cash"
                    screen = "map"
                },
                onBack = { screen = "map" }
            )
            "topup" -> TopUpScreen(
                onAmountSelected = { amount ->
                    selectedTopUpAmount = amount
                    paymentMode = "Tokens"
                    screen = "blik_entry"
                },
                onBack = { screen = "payment_method" }
            )
            "blik_entry" -> BlikEntryScreen(
                onBlikConfirmed = {
                    val newBalance = globalBalance + selectedTopUpAmount
                    globalBalance = newBalance
                    currentUser?.let { user ->
                        scope.launch {
                            try {
                                val updatedUser = user.copy(balance = newBalance)
                                withContext(Dispatchers.IO) { db.userDao().insertUser(updatedUser) }
                                currentUser = updatedUser
                                apiService.syncUser(updatedUser)
                            } catch (e: Exception) { e.printStackTrace() }
                            screen = "map"
                        }
                    } ?: run { screen = "map" }
                },
                onBack = { screen = "topup" }
            )
        }
    }
}

@Composable
fun PhoneScreen(onNext: (String) -> Unit) {
    var phone by remember { mutableStateOf("") }
    Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Enter Your Phone Number", style = MaterialTheme.typography.headlineSmall, color = Color.Black)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Phone") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { if (phone.isNotEmpty()) onNext(phone) },
                enabled = phone.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Send Code") }
        }
    }
}

@Composable
fun OtpScreen(otp: String, onNext: () -> Unit) {
    var code by remember { mutableStateOf("") }
    val formattedOtp = if (otp.length == 6) "${otp.take(3)}-${otp.drop(3)}" else otp
    Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Enter SMS Code", style = MaterialTheme.typography.headlineSmall, color = Color.Black)
            Spacer(Modifier.height(8.dp))
            Text(text = "Your verification code: $formattedOtp", color = LyricBlue, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(24.dp))
            OutlinedTextField(
                value = code,
                onValueChange = { if (it.length <= 6) code = it },
                label = { Text("Verification Code") },
                placeholder = { Text("123456") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { if (code == otp) onNext() },
                enabled = code.length == 6,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Confirm") }
        }
    }
}

@Composable
fun ProfileScreen(onSave: (String, String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var surname by remember { mutableStateOf("") }
    var selectedGender by remember { mutableStateOf("") }
    Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
        Column(modifier = Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
            Text("Create Your Profile", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = surname, onValueChange = { surname = it }, label = { Text("Surname") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { selectedGender = "Male" }, modifier = Modifier.weight(1f), colors = ButtonDefaults.outlinedButtonColors(containerColor = if (selectedGender == "Male") MaterialTheme.colorScheme.primaryContainer else Color.Transparent)) { Text("Male") }
                OutlinedButton(onClick = { selectedGender = "Female" }, modifier = Modifier.weight(1f), colors = ButtonDefaults.outlinedButtonColors(containerColor = if (selectedGender == "Female") MaterialTheme.colorScheme.primaryContainer else Color.Transparent)) { Text("Female") }
            }
            Spacer(Modifier.height(24.dp))
            Button(onClick = { onSave(name, surname, selectedGender) }, enabled = name.isNotEmpty() && surname.isNotEmpty() && selectedGender.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text("Save and Continue") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(balance: Int, paymentMode: String, apiService: ApiService, onUpdateBalance: (Int) -> Unit, onTopUp: () -> Unit, onStartRide: (String, String, Int) -> Unit, onViewAccount: () -> Unit) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }
    val wroclawFallback = LatLng(51.1079, 17.0385)
    var userLocation by remember { mutableStateOf(wroclawFallback) }
    var originName by remember { mutableStateOf("Current Location") }
    var destination by remember { mutableStateOf("") }
    var destinationLocation by remember { mutableStateOf<LatLng?>(null) }
    var suggestions by remember { mutableStateOf(emptyList<Address>()) }
    var selectedCategory by remember { mutableStateOf(taxiCategories[0]) }
    var distanceKm by remember { mutableDoubleStateOf(0.0) }
    var cost by remember { mutableIntStateOf(0) }
    var drivers by remember { mutableStateOf(emptyList<Driver>()) }
    val geocoder = remember { Geocoder(context, Locale.getDefault()) }
    var hasPermission by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasPermission = it }

    LaunchedEffect(Unit) { if (!hasPermission) launcher.launch(Manifest.permission.ACCESS_FINE_LOCATION) }
    LaunchedEffect(Unit) {
        while (true) {
            try {
                val res = apiService.getDrivers()
                if (res.isSuccessful) drivers = res.body() ?: emptyList()
            } catch (e: Exception) { e.printStackTrace() }
            delay(10000)
        }
    }

    DisposableEffect(hasPermission) {
        val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000).build()
        val cb = object : LocationCallback() {
            override fun onLocationResult(res: LocationResult) {
                res.lastLocation?.let {
                    userLocation = LatLng(it.latitude, it.longitude)
                    coroutineScope.launch(Dispatchers.IO) {
                        try {
                            @Suppress("DEPRECATION")
                            val addr = geocoder.getFromLocation(it.latitude, it.longitude, 1)
                            if (!addr.isNullOrEmpty()) originName = addr[0].getAddressLine(0)
                        } catch (e: Exception) { e.printStackTrace() }
                    }
                }
            }
        }
        if (hasPermission) try { fusedLocationClient.requestLocationUpdates(req, cb, Looper.getMainLooper()) } catch (e: SecurityException) { e.printStackTrace() }
        onDispose { try { fusedLocationClient.removeLocationUpdates(cb) } catch(e: Exception) {} }
    }

    LaunchedEffect(destination) {
        if (destination.length > 3 && destinationLocation == null) {
            delay(600)
            withContext(Dispatchers.IO) {
                try {
                    val q = if (destination.lowercase().contains("wroclaw")) destination else "$destination, Wroclaw"
                    @Suppress("DEPRECATION")
                    val addr = geocoder.getFromLocationName(q, 5)
                    suggestions = addr ?: emptyList()
                } catch (ignore: Exception) { suggestions = emptyList() }
            }
        } else suggestions = emptyList()
    }

    LaunchedEffect(userLocation, destinationLocation, selectedCategory) {
        destinationLocation?.let {
            val res = FloatArray(1)
            Location.distanceBetween(userLocation.latitude, userLocation.longitude, it.latitude, it.longitude, res)
            distanceKm = res[0].toDouble() / 1000.0
            cost = (distanceKm * selectedCategory.multiplier).toInt().coerceAtLeast(20)
        } ?: run { distanceKm = 0.0; cost = 0 }
    }

    val cameraState = rememberCameraPositionState { position = CameraPosition.fromLatLngZoom(wroclawFallback, 13f) }

    Box(modifier = Modifier.fillMaxSize()) {
        GoogleMap(modifier = Modifier.fillMaxSize(), cameraPositionState = cameraState, properties = MapProperties(isMyLocationEnabled = hasPermission), uiSettings = MapUiSettings(myLocationButtonEnabled = false), contentPadding = PaddingValues(bottom = 320.dp)) {
            Marker(state = rememberMarkerState(position = userLocation), title = "My Location")
            destinationLocation?.let { Marker(state = rememberMarkerState(position = it), title = "Target: $destination") }
            for (driver in drivers) {
                Marker(state = rememberMarkerState(position = LatLng(driver.lat, driver.lng)), title = driver.name, snippet = "${driver.brand} ${driver.model}", icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE))
            }
        }
        Row(modifier = Modifier.padding(16.dp).statusBarsPadding().fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            SmallFloatingActionButton(onClick = onViewAccount, containerColor = Color.White) { Icon(Icons.Filled.History, "Account") }
            SmallFloatingActionButton(onClick = { context.startActivity(Intent(Intent.ACTION_DIAL, "tel:112".toUri())) }, containerColor = Color.Red, contentColor = Color.White) { Icon(Icons.Filled.Phone, "SOS") }
        }
        Column(modifier = Modifier.padding(end = 16.dp, bottom = 330.dp).align(Alignment.BottomEnd), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallFloatingActionButton(onClick = { coroutineScope.launch { cameraState.animate(CameraUpdateFactory.zoomIn()) } }, containerColor = Color.White) { Icon(Icons.Filled.ZoomIn, "+") }
            SmallFloatingActionButton(onClick = { coroutineScope.launch { cameraState.animate(CameraUpdateFactory.zoomOut()) } }, containerColor = Color.White) { Icon(Icons.Filled.ZoomOut, "-") }
            SmallFloatingActionButton(onClick = { coroutineScope.launch { cameraState.animate(CameraUpdateFactory.newLatLngZoom(userLocation, 15f)) } }, containerColor = Color.White) { Icon(Icons.Filled.MyLocation, "Loc") }
        }
        Surface(modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter), shape = MaterialTheme.shapes.large, tonalElevation = 8.dp, color = Color.White) {
            Column(modifier = Modifier.padding(16.dp).navigationBarsPadding()) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = onTopUp) { 
                        Icon(Icons.Default.Add, null)
                        Spacer(Modifier.width(4.dp))
                        Text(if (paymentMode == "Cash") "Payment: Cash" else "Balance: $balance BRT", fontWeight = FontWeight.Bold, color = Color.Black) 
                    }
                    if (distanceKm > 0) Text(String.format(Locale.getDefault(), "%.1f km", distanceKm), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
                OutlinedTextField(value = destination, onValueChange = { destination = it; destinationLocation = null }, placeholder = { Text("Where to? (Wroclaw)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                if (suggestions.isNotEmpty() && destinationLocation == null) {
                    Card(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), elevation = CardDefaults.cardElevation(4.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column { suggestions.forEach { address ->
                            val full = address.getAddressLine(0)
                            Text(full, modifier = Modifier.fillMaxWidth().clickable {
                                destination = full; destinationLocation = LatLng(address.latitude, address.longitude)
                                coroutineScope.launch { cameraState.animate(CameraUpdateFactory.newLatLngZoom(destinationLocation!!, 15f)) }
                            }.padding(12.dp))
                        } }
                    }
                }
                if (destinationLocation != null) {
                    Spacer(Modifier.height(16.dp)); Text("Select Category", color = Color.Black)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(taxiCategories) { cat ->
                            val sel = selectedCategory.id == cat.id
                            Card(onClick = { selectedCategory = cat }, colors = CardDefaults.cardColors(containerColor = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.width(100.dp)) {
                                Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(cat.icon, fontSize = 24.sp); Text(cat.name, style = MaterialTheme.typography.labelMedium); Text("${(distanceKm * cat.multiplier).toInt().coerceAtLeast(20)} BRT", fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp)); Button(onClick = { 
                        if (paymentMode == "Cash") {
                            onStartRide(originName, destination, cost)
                        } else if (cost in 1..balance) { 
                            onUpdateBalance(balance - cost)
                            onStartRide(originName, destination, cost) 
                        } else onTopUp() 
                    }, modifier = Modifier.fillMaxWidth()) { 
                        Text(if (paymentMode == "Cash" || balance >= cost) "Start Ride ($cost BRT)" else "Insufficient Balance") 
                    }
                }
            }
        }
    }
}

@Composable
fun SearchingDriverScreen(apiService: ApiService, onDriverFound: (Driver) -> Unit, onNoDriverFound: () -> Unit) {
    LaunchedEffect(Unit) {
        repeat(5) {
            try {
                val res = apiService.getDrivers()
                if (res.isSuccessful) {
                    val d = res.body() ?: emptyList()
                    if (d.isNotEmpty()) { onDriverFound(d.random()); return@LaunchedEffect }
                }
            } catch (e: Exception) { e.printStackTrace() }
            delay(3000)
        }
        onNoDriverFound()
    }
    Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) { CircularProgressIndicator(color = LyricBlue); Spacer(Modifier.height(24.dp)); Text("Searching for Driver...", style = MaterialTheme.typography.headlineSmall) }
    }
}

@Composable
fun RideDetailsScreen(driver: Driver?, userPhone: String, onFinished: () -> Unit) {
    val pin = remember(userPhone) { userPhone.takeLast(4).ifEmpty { "0000" } }
    Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
        Column(modifier = Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("Driver Found!", color = Color.Green, style = MaterialTheme.typography.headlineSmall)
            Card(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Driver: ${driver?.name ?: "Unknown"}")
                    Text("Car: ${driver?.brand ?: ""} ${driver?.model ?: ""}")
                    Text("Plate: ${driver?.plate ?: ""}", fontWeight = FontWeight.Bold)
                }
            }
            Text("PIN: $pin", style = MaterialTheme.typography.displayMedium, color = LyricBlue, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(48.dp)); Button(onClick = onFinished, modifier = Modifier.fillMaxWidth()) { Text("Finish Ride") }
        }
    }
}

@Composable
fun TopUpScreen(onAmountSelected: (Int) -> Unit, onBack: () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
        Column(modifier = Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
            Text("Top Up Balance", style = MaterialTheme.typography.headlineMedium)
            listOf(20, 50, 100).forEach { amt -> Button(onClick = { onAmountSelected(amt) }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) { Text("$amt BRToken") } }
            TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
        }
    }
}

@Composable
fun PaymentMethodScreen(onBlikSelected: () -> Unit, onCashSelected: () -> Unit, onBack: () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
        Column(modifier = Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
            Text("Payment Method", style = MaterialTheme.typography.headlineMedium)
            Button(onClick = onBlikSelected, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) { Text("BLIK") }
            Button(onClick = onCashSelected, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) { Text("Cash") }
            TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
        }
    }
}

@Composable
fun BlikEntryScreen(onBlikConfirmed: () -> Unit, onBack: () -> Unit) {
    var code by remember { mutableStateOf("") }
    Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
        Column(modifier = Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
            Text("BLIK Code", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(value = code, onValueChange = { if (it.length <= 6) code = it }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Button(onClick = onBlikConfirmed, enabled = code.length == 6, modifier = Modifier.fillMaxWidth().padding(top = 24.dp)) { Text("Confirm") }
            TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(onBack: () -> Unit, onLogout: () -> Unit) {
    val context = LocalContext.current
    val db = remember { AppDatabase.getDatabase(context) }
    val trips by db.tripDao().getAllTrips().collectAsState(initial = emptyList())
    val sdf = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }
    Scaffold(topBar = { CenterAlignedTopAppBar(title = { Text("My Account") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } }) }) { p ->
        Column(modifier = Modifier.fillMaxSize().padding(p)) {
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(trips.reversed()) { t -> Card(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(sdf.format(Date(t.timestamp))); Text("${t.cost} BRT", fontWeight = FontWeight.Bold) }
                        Text("From: ${t.origin}"); Text("To: ${t.destination}")
                    }
                } }
            }
            Button(onClick = onLogout, modifier = Modifier.fillMaxWidth().padding(16.dp), colors = ButtonDefaults.buttonColors(containerColor = Color.Red)) { Text("Log Out") }
        }
    }
}
