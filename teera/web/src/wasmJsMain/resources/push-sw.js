// Teera's notifications while the page is closed (Firebase Cloud Messaging). Firebase shows
// each one itself; a tap opens the game at the link the server sent (a room's, or the game's).
importScripts("https://www.gstatic.com/firebasejs/10.12.2/firebase-app-compat.js");
importScripts("https://www.gstatic.com/firebasejs/10.12.2/firebase-messaging-compat.js");

const appId = new URL(self.location.href).searchParams.get("app") || "";
firebase.initializeApp({
  apiKey: "AIzaSyAj5PdmihFYkn2IZi9Muk8RHe168STyzOI",
  projectId: "teera-eb215",
  messagingSenderId: "825571352727",
  appId,
});
firebase.messaging();
