# CS4530_u1323769_u6047873_u1414035
Serena Hering u6047873
Shea Jensen u1323769
Caroline Zurcher u1414035

## Running Phase 4 (cloud features)

Sign-in and drawing details use Firebase (Authentication + Firestore). Drawing
images are stored on the class Ktor server in `server/` instead of Firebase
Storage (so no paid Firebase plan is needed).

1. Start the image server (needs JDK 21):
   ```
   cd server
   ./gradlew run
   ```
   Wait for `Responding at http://0.0.0.0:8080`. Uploaded images are saved in `server/uploads/`.
2. Put `google-services.json` (shared privately, not in git) in `DrawingApp/app/`.
3. Run the app from Android Studio on an emulator. The emulator reaches the
   server at `http://10.0.2.2:8080`. To use a different address, add
   `IMAGE_SERVER_URL=http://<address>:8080` to `DrawingApp/local.properties`.
