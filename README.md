# 🚖 BRT Taxi - Passenger App

The **BRT Taxi Passenger App** is an Android-based ride-sharing application designed for riders. It provides a seamless and reliable way to request rides, track drivers in real-time, and manage trips efficiently.

---

## ✨ Features

- **Ride Hailing**  
  Quickly request rides to your desired destination.

- **Real-Time Tracking**  
  Track your driver’s live location on the map.

- **Secure Authentication**  
  Safe login system with protected user data.

- **Intuitive UI**  
  Clean, map-focused interface for an easy user experience.

- **Trip Updates**  
  Receive real-time updates about ride status and driver activity.

---

## 🧠 Architecture Overview

- **MVVM Architecture**
- Clear separation of UI, business logic, and data layers
- Lifecycle-aware components
- Scalable and maintainable structure

---

## 🌍 API & Backend Integration

- RESTful API communication
- JSON-based data exchange
- Token/session-based authentication
- Real-time updates (Firebase / WebSocket optional)

> ⚠️ Configure your API base URL before running the application.

---

## 📍 Maps & Location Services

- Google Maps SDK integration
- Live GPS tracking
- Pickup & destination visualization
- Location permission handling

---

## ⚙️ Setup Instructions

1. **Clone the Repository**
   ```bash
   git clone https://github.com/Olpiska/BRT-Taxi-ridesharring-app-Passanger.git
   ```

2. **Open in Android Studio**  
   Use the latest stable version of Android Studio.

3. **Configure Environment**
   - Add your API base URL
   - Add your Google Maps API key

4. **Sync Gradle**
   ```bash
   ./gradlew build
   ```

5. **Run Application**
   - Use a physical Android device, or
   - Launch an Android Emulator

---

## 💻 Development Stack

- **Android Platform**
- **Kotlin / Java**
- **Gradle Build System**
- **Google Maps SDK**
- **REST APIs / Firebase (optional)**

---

## 🔐 Environment Variables

Example configuration:

```
API_BASE_URL=https://api.example.com/
MAPS_API_KEY=your_google_maps_key
```

---

## 🧪 Testing

```bash
./gradlew test
./gradlew connectedAndroidTest
```

---

## 🤝 Contributing

To maintain code quality:

```bash
./gradlew lint
./gradlew build
```

Guidelines:
- Follow **MVVM architecture**
- Write clean and maintainable code
- Use clear commit messages
- Test features before opening a PR

---

## 📄 License

This project is licensed under the MIT License.
