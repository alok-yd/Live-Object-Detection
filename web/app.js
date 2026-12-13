const $ = (id) => document.getElementById(id);

const MEDIAPIPE_VERSION = "1.4.0";
const WASM_ROOT = "https://cdn.jsdelivr.net/npm/@mediapipe/tasks-vision@" + MEDIAPIPE_VERSION + "/wasm";
const MEDIAPIPE_MODULE = "https://cdn.jsdelivr.net/npm/@mediapipe/tasks-vision@" + MEDIAPIPE_VERSION + "/vision_bundle.mjs";
const MODEL_URL = "https://storage.googleapis.com/mediapipe-models/object_detector/efficientdet_lite0/float16/1/efficientdet_lite0.tflite";

const state = {
  detector: null,
  stream: null,
  running: false,
  starting: false,
  animationId: null,
  lastInferenceAt: 0,
  lastVideoTime: -1,
  detections: [],
  confidenceThreshold: 0.40,
  facingMode: "environment",
  speechEnabled: true,
  recognition: null,
  listening: false,
  language: "en-IN",
  lastSpokenSignature: "",
  lastAutoSpeechAt: 0,
  installPrompt: null,
  cameraError: ""
};

const video = $("cameraFeed");
const canvas = $("overlayCanvas");
const canvasContext = canvas.getContext("2d");

function setStatus(message, mode = "neutral") {
  $("statusText").textContent = message;
  $("sessionStatus")?.classList.remove("active", "loading");
  const status = document.querySelector(".session-status");
  status.classList.toggle("active", mode === "active");
  status.classList.toggle("loading", mode === "loading");
  $("statusDot").dataset.mode = mode;
}

function showMessage(message, kind = "neutral") {
  const target = $("assistantMessage");
  target.textContent = message;
  target.classList.remove("error", "success");
  if (kind === "error" || kind === "success") target.classList.add(kind);
}

function announce(text, options = {}) {
  if (!state.speechEnabled || !("speechSynthesis" in window) || !text) return;
  if (options.cancel !== false) window.speechSynthesis.cancel();
  const utterance = new SpeechSynthesisUtterance(text);
  utterance.lang = state.language;
  utterance.rate = 0.94;
  utterance.pitch = 1;
  window.speechSynthesis.speak(utterance);
}

function currentZone(detection) {
  const box = detection.box;
  const centerX = (box.originX + box.width / 2) / Math.max(1, video.videoWidth);
  if (centerX < 0.34) return "left side of the camera image";
  if (centerX > 0.66) return "right side of the camera image";
  return "centre of the camera image";
}

function compactZone(zone) {
  if (zone.startsWith("left")) return "Left image";
  if (zone.startsWith("right")) return "Right image";
  return "Centre image";
}

function sceneDescription(items = state.detections) {
  if (!items.length) {
    return "I cannot confidently identify any objects in the current camera view. This does not mean the area is clear.";
  }
  const parts = items.slice(0, 6).map((item) => item.label + " near the " + item.zone);
  const count = items.length;
  const prefix = count === 1 ? "I detect one object" : "I detect " + count + " objects";
  return prefix + ": " + parts.join("; ") + ". These positions describe the camera image only.";
}

function sceneContext() {
  const observations = state.detections.map((item) => ({
    label: item.label,
    confidence_percent: Math.round(item.score * 100),
    camera_image_region: compactZone(item.zone)
  }));
  return JSON.stringify({
    source: "on-device browser object detector",
    observations,
    note: "Camera-image regions are not physical directions or distances. An empty detection list does not mean the scene is clear."
  });
}

function updateSceneUI() {
  const items = state.detections;
  $("objectCount").textContent = String(items.length);
  $("sceneSummary").textContent = state.running
    ? sceneDescription(items)
    : "Start your camera to receive a spoken description of objects in view.";
  $("lastUpdated").textContent = state.running ? "Just now" : "Not started";
  $("repeatButton").disabled = !state.running;
  $("cloudButton").disabled = !state.running || $("cloudButton").dataset.available !== "true";
  const list = $("detectionList");
  list.replaceChildren();
  if (!items.length) {
    const empty = document.createElement("li");
    empty.className = "empty-list";
    empty.textContent = state.running
      ? "No objects confidently detected in this frame."
      : "No objects detected yet.";
    list.append(empty);
    return;
  }
  for (const item of items) {
    const li = document.createElement("li");
    li.className = "detection-item";
    const name = document.createElement("span");
    name.className = "detection-name";
    name.textContent = item.label;
    const zone = document.createElement("span");
    zone.className = "detection-zone";
    zone.textContent = compactZone(item.zone);
    const score = document.createElement("span");
    score.className = "detection-score";
    score.textContent = Math.round(item.score * 100) + "%";
    li.append(name, zone, score);
    list.append(li);
  }
}

function normalizeDetections(result) {
  return (result?.detections || []).map((detection) => {
    const category = detection.categories?.[0] || {};
    return {
      label: category.displayName || category.categoryName || "Object",
      score: Number(category.score || 0),
      box: detection.boundingBox
    };
  })
    .filter((item) => item.box && item.score >= state.confidenceThreshold)
    .map((item) => ({ ...item, zone: currentZone(item) }))
    .sort((a, b) => b.score - a.score);
}

function maybeAutoSpeak() {
  if (!state.speechEnabled || !state.detections.length) {
    if (!state.detections.length) state.lastSpokenSignature = "";
    return;
  }
  const signature = state.detections
    .map((item) => item.label + ":" + compactZone(item.zone))
    .sort()
    .join("|");
  const now = performance.now();
  if (signature !== state.lastSpokenSignature && now - state.lastAutoSpeechAt > 7000) {
    state.lastSpokenSignature = signature;
    state.lastAutoSpeechAt = now;
    announce(sceneDescription());
  }
}

function resizeCanvas() {
  const rect = canvas.getBoundingClientRect();
  const dpr = Math.max(1, window.devicePixelRatio || 1);
  const width = Math.round(rect.width * dpr);
  const height = Math.round(rect.height * dpr);
  if (canvas.width !== width || canvas.height !== height) {
    canvas.width = width;
    canvas.height = height;
  }
}

function paintOverlay() {
  resizeCanvas();
  const width = canvas.clientWidth;
  const height = canvas.clientHeight;
  const dpr = canvas.width / Math.max(1, width);
  canvasContext.clearRect(0, 0, canvas.width, canvas.height);
  if (!state.running || !video.videoWidth || !video.videoHeight) return;

  // The video uses object-fit: contain. Keep boxes aligned with the visible video area.
  const scale = Math.min(width / video.videoWidth, height / video.videoHeight);
  const offsetX = (width - video.videoWidth * scale) / 2;
  const offsetY = (height - video.videoHeight * scale) / 2;

  for (const item of state.detections) {
    const box = item.box;
    const x = (offsetX + box.originX * scale) * dpr;
    const y = (offsetY + box.originY * scale) * dpr;
    const w = box.width * scale * dpr;
    const h = box.height * scale * dpr;
    const color = item.zone.startsWith("left") ? "#78b4ff" : item.zone.startsWith("right") ? "#d9a5ff" : "#63e6c0";
    canvasContext.lineWidth = 2.5 * dpr;
    canvasContext.strokeStyle = color;
    canvasContext.fillStyle = color + "20";
    canvasContext.fillRect(x, y, w, h);
    canvasContext.strokeRect(x, y, w, h);

    const label = item.label + " " + Math.round(item.score * 100) + "%";
    canvasContext.font = "600 " + (12 * dpr) + "px sans-serif";
    const labelWidth = canvasContext.measureText(label).width + 14 * dpr;
    const labelHeight = 23 * dpr;
    const labelY = Math.max(0, y - labelHeight);
    canvasContext.fillStyle = color;
    canvasContext.fillRect(x, labelY, labelWidth, labelHeight);
    canvasContext.fillStyle = "#07111f";
    canvasContext.fillText(label, x + 7 * dpr, labelY + 15.5 * dpr);
  }
}

async function loadDetector() {
  if (state.detector) return state.detector;
  showMessage("Loading the on-device object detection model. The first load needs an internet connection.");
  setStatus("Loading AI vision model", "loading");
  const visionModule = await import(MEDIAPIPE_MODULE);
  const visionFiles = await visionModule.FilesetResolver.forVisionTasks(WASM_ROOT);
  const options = {
    baseOptions: { modelAssetPath: MODEL_URL, delegate: "GPU" },
    runningMode: "VIDEO",
    scoreThreshold: 0.25,
    maxResults: 15,
    displayNamesLocale: "en"
  };

  try {
    state.detector = await visionModule.ObjectDetector.createFromOptions(visionFiles, options);
  } catch (gpuError) {
    console.warn("GPU delegate could not be initialized; retrying with CPU.", gpuError);
    options.baseOptions.delegate = "CPU";
    state.detector = await visionModule.ObjectDetector.createFromOptions(visionFiles, options);
  }
  return state.detector;
}

async function startCamera() {
  if (state.running || state.starting) return;
  state.starting = true;
  $("startButton").disabled = true;
  $("flipButton").disabled = true;
  $("startButton").querySelector("span").textContent = "Starting…";
  try {
    if (!window.isSecureContext && location.hostname !== "localhost") {
      throw new Error("Camera access requires HTTPS. Open this application using its secure Render URL.");
    }
    if (!navigator.mediaDevices?.getUserMedia) {
      throw new Error("This browser does not support camera access. Try the latest Chrome, Edge, or Safari.");
    }
    setStatus("Requesting camera access", "loading");
    const stream = await navigator.mediaDevices.getUserMedia({
      audio: false,
      video: {
        facingMode: { ideal: state.facingMode },
        width: { ideal: 1280 },
        height: { ideal: 720 },
        frameRate: { ideal: 24, max: 30 }
      }
    });
    state.stream = stream;
    video.srcObject = stream;
    await video.play();

    await loadDetector();
    state.running = true;
    state.lastVideoTime = -1;
    state.lastInferenceAt = 0;
    state.lastSpokenSignature = "";
    $("cameraStage").classList.add("is-live");
    $("cameraPlaceholder").hidden = true;
    $("startButton").disabled = true;
    $("startButton").querySelector("span").textContent = "Camera running";
    $("stopButton").disabled = false;
    $("flipButton").disabled = false;
    $("listenButton").disabled = !("SpeechRecognition" in window || "webkitSpeechRecognition" in window);
    $("fpsLabel").textContent = "Live inference";
    setStatus("Camera and detection are running", "active");
    showMessage("Camera is active. Objects are analysed locally in your browser.", "success");
    updateSceneUI();
    state.animationId = requestAnimationFrame(detectionLoop);
    announce("VisionGuide is active. I will describe objects recognised in the camera image.");
  } catch (error) {
    console.error(error);
    if (state.stream) state.stream.getTracks().forEach((track) => track.stop());
    state.stream = null;
    video.srcObject = null;
    state.running = false;
    setStatus("Camera could not start", "neutral");
    const message = error?.name === "NotAllowedError"
      ? "Camera permission was denied. Allow camera access in your browser settings and try again."
      : error?.name === "NotFoundError"
        ? "No camera was found on this device."
        : (error?.message || "Unable to start the camera or load the detection model.");
    showMessage(message, "error");
    $("cameraPlaceholder").hidden = false;
    $("cameraStage").classList.remove("is-live");
  } finally {
    state.starting = false;
    $("startButton").disabled = state.running;
    $("startButton").querySelector("span").textContent = state.running ? "Camera running" : "Start camera";
    $("flipButton").disabled = !state.running;
  }
}

function stopCamera(announceStop = false) {
  state.running = false;
  if (state.animationId !== null) cancelAnimationFrame(state.animationId);
  state.animationId = null;
  if (state.stream) state.stream.getTracks().forEach((track) => track.stop());
  state.stream = null;
  video.pause();
  video.srcObject = null;
  state.detections = [];
  state.lastSpokenSignature = "";
  canvasContext.clearRect(0, 0, canvas.width, canvas.height);
  $("cameraPlaceholder").hidden = false;
  $("cameraStage").classList.remove("is-live");
  $("startButton").disabled = false;
  $("startButton").querySelector("span").textContent = "Start camera";
  $("stopButton").disabled = true;
  $("flipButton").disabled = true;
  $("listenButton").disabled = true;
  $("fpsLabel").textContent = "Waiting for camera";
  setStatus("Camera is off");
  showMessage("Camera stopped. No more frames are being analysed.");
  updateSceneUI();
  if (announceStop) announce("Camera stopped.");
}

function detectionLoop() {
  if (!state.running) return;
  const now = performance.now();
  if (
    video.readyState >= HTMLMediaElement.HAVE_CURRENT_DATA &&
    video.currentTime !== state.lastVideoTime &&
    now - state.lastInferenceAt >= 180
  ) {
    state.lastVideoTime = video.currentTime;
    state.lastInferenceAt = now;
    try {
      const result = state.detector.detectForVideo(video, now);
      state.detections = normalizeDetections(result);
      updateSceneUI();
      maybeAutoSpeak();
    } catch (error) {
      console.error("Object detection failed:", error);
      showMessage("The detector encountered a frame error. Camera preview remains active.");
    }
  }
  paintOverlay();
  state.animationId = requestAnimationFrame(detectionLoop);
}

function toggleSpeech() {
  state.speechEnabled = !state.speechEnabled;
  $("speechToggle").setAttribute("aria-pressed", String(state.speechEnabled));
  $("speechToggleLabel").textContent = state.speechEnabled ? "Speech on" : "Speech off";
  if (!state.speechEnabled && "speechSynthesis" in window) window.speechSynthesis.cancel();
  if (state.speechEnabled) announce("Speech guidance is on.");
}

function describeRegion(region) {
  const relevant = state.detections.filter((item) => {
    if (region === "left") return item.zone.startsWith("left");
    if (region === "right") return item.zone.startsWith("right");
    return item.zone.startsWith("centre");
  });
  if (!relevant.length) {
    return "I do not confidently detect an object in the " + region + " side of the camera image right now. This does not mean that area is clear.";
  }
  return relevant.map((item) => item.label + " on the " + item.zone).join(". ") + ".";
}

async function askCloudAssistant() {
  if (!state.running) {
    showMessage("Start the camera before asking for a scene explanation.", "error");
    return;
  }
  const button = $("cloudButton");
  button.disabled = true;
  const original = $("cloudStatus").textContent;
  $("cloudStatus").textContent = "Asking Gemini…";
  showMessage("Sending text-only detector observations to the optional assistant.");
  try {
    const response = await fetch("/v1/describe", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ scene_context: sceneContext() })
    });
    const data = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(data.detail || "Assistant request failed with HTTP " + response.status + ".");
    const text = data.text || "The assistant returned no description.";
    showMessage(text + (data.model ? "  ·  " + data.model : ""), "success");
    announce(text);
  } catch (error) {
    showMessage(error.message || "Unable to reach the assistant service.", "error");
  } finally {
    $("cloudStatus").textContent = original;
    button.disabled = !state.running || button.dataset.available !== "true";
  }
}

function handleVoiceCommand(rawText) {
  const text = rawText.toLowerCase().trim();
  if (!text) return;
  $("liveRegion").textContent = "You said: " + rawText;
  showMessage("Heard: “" + rawText + "”");
  if (text.includes("mute") || text.includes("speech off") || text.includes("stop speaking")) {
    state.speechEnabled = false;
    $("speechToggle").setAttribute("aria-pressed", "false");
    $("speechToggleLabel").textContent = "Speech off";
    if ("speechSynthesis" in window) window.speechSynthesis.cancel();
    showMessage("Speech guidance is off.");
    return;
  }
  if (text.includes("unmute") || text.includes("speech on") || text.includes("enable speech")) {
    state.speechEnabled = true;
    $("speechToggle").setAttribute("aria-pressed", "true");
    $("speechToggleLabel").textContent = "Speech on";
    announce("Speech guidance is on.");
    return;
  }
  if (text.includes("repeat") || text.includes("again")) {
    announce(sceneDescription());
    return;
  }
  if (text.includes("left")) {
    announce(describeRegion("left"));
    return;
  }
  if (text.includes("right")) {
    announce(describeRegion("right"));
    return;
  }
  if (text.includes("centre") || text.includes("center")) {
    announce(describeRegion("centre"));
    return;
  }
  if (text.includes("ask ai") || text.includes("ask gemini") || text.includes("explain with ai")) {
    askCloudAssistant();
    return;
  }
  if (text.includes("start camera") || text.includes("camera on")) {
    startCamera();
    return;
  }
  if (text.includes("stop camera") || text.includes("camera off")) {
    stopCamera(true);
    return;
  }
  if (text.includes("describe") || text.includes("what do you see") || text.includes("what is in front")) {
    announce(sceneDescription());
    return;
  }
  if (text.includes("help")) {
    announce("You can ask me to describe the scene, tell you what is on the left, centre or right side of the camera image, repeat, or mute speech.");
    return;
  }
  announce("I did not recognise that command. Try saying describe the scene, left, right, repeat, or help.");
}

function setupSpeechRecognition() {
  const Recognition = window.SpeechRecognition || window.webkitSpeechRecognition;
  if (!Recognition) {
    $("listenButton").disabled = true;
    showMessage("Voice recognition is not supported in this browser. You can still use the buttons and spoken output.");
    return;
  }
  const recognition = new Recognition();
  recognition.continuous = false;
  recognition.interimResults = false;
  recognition.maxAlternatives = 1;
  recognition.lang = state.language;
  recognition.onstart = () => {
    state.listening = true;
    $("listenButton").querySelector("span").textContent = "Listening…";
    showMessage("Listening for a voice command.");
  };
  recognition.onresult = (event) => {
    const transcript = event.results?.[0]?.[0]?.transcript || "";
    handleVoiceCommand(transcript);
  };
  recognition.onerror = (event) => {
    const messages = {
      "not-allowed": "Microphone permission was denied. Allow microphone access in your browser settings.",
      "audio-capture": "No microphone is available.",
      "network": "The browser speech-recognition service is unavailable. Try again or use the buttons."
    };
    showMessage(messages[event.error] || "Voice recognition stopped: " + event.error, "error");
  };
  recognition.onend = () => {
    state.listening = false;
    $("listenButton").querySelector("span").textContent = "Ask by voice";
  };
  state.recognition = recognition;
}

function listenForCommand() {
  if (!state.recognition) setupSpeechRecognition();
  if (!state.recognition) return;
  if (state.listening) {
    state.recognition.stop();
    return;
  }
  state.recognition.lang = $("languageSelect").value;
  try {
    state.recognition.start();
  } catch (error) {
    showMessage("Voice input is already active. Please try again in a moment.", "error");
  }
}

async function checkBackend() {
  try {
    const response = await fetch("/health", { cache: "no-store" });
    if (!response.ok) throw new Error("Backend health check failed.");
    const data = await response.json();
    const available = Boolean(data.assistant_configured);
    $("cloudButton").dataset.available = String(available);
    $("cloudButton").disabled = !available || !state.running;
    $("cloudStatus").textContent = available
      ? "Gemini connected · text observations only"
      : "Not configured on this deployment";
  } catch (error) {
    $("cloudButton").dataset.available = "false";
    $("cloudStatus").textContent = "Assistant service unavailable";
  }
}

function setupInstallPrompt() {
  window.addEventListener("beforeinstallprompt", (event) => {
    event.preventDefault();
    state.installPrompt = event;
    $("installButton").hidden = false;
  });
  $("installButton").addEventListener("click", async () => {
    if (!state.installPrompt) return;
    state.installPrompt.prompt();
    await state.installPrompt.userChoice;
    state.installPrompt = null;
    $("installButton").hidden = true;
  });
}

function setupHelpDialog() {
  const dialog = $("helpDialog");
  $("helpButton").addEventListener("click", () => dialog.showModal());
  $("closeHelpButton").addEventListener("click", () => dialog.close());
  $("helpDoneButton").addEventListener("click", () => dialog.close());
}

$("startButton").addEventListener("click", startCamera);
$("stopButton").addEventListener("click", () => stopCamera(true));
$("flipButton").addEventListener("click", async () => {
  state.facingMode = state.facingMode === "environment" ? "user" : "environment";
  stopCamera(false);
  await startCamera();
});
$("repeatButton").addEventListener("click", () => announce(sceneDescription()));
$("speechToggle").addEventListener("click", toggleSpeech);
$("listenButton").addEventListener("click", listenForCommand);
$("cloudButton").addEventListener("click", askCloudAssistant);
$("confidenceRange").addEventListener("input", (event) => {
  state.confidenceThreshold = Number(event.target.value) / 100;
  $("confidenceValue").textContent = event.target.value + "%";
  if (state.running) updateSceneUI();
});
$("languageSelect").addEventListener("change", (event) => {
  state.language = event.target.value;
  if (state.recognition) state.recognition.lang = state.language;
});
document.querySelectorAll("[data-command]").forEach((button) => {
  button.addEventListener("click", () => handleVoiceCommand(button.dataset.command));
});

setupSpeechRecognition();
setupHelpDialog();
setupInstallPrompt();
checkBackend();

if ("serviceWorker" in navigator && location.protocol.startsWith("http")) {
  window.addEventListener("load", () => {
    navigator.serviceWorker.register("/sw.js").catch((error) => console.warn("Service worker registration failed:", error));
  });
}
window.addEventListener("resize", paintOverlay);
window.addEventListener("beforeunload", () => {
  if (state.stream) state.stream.getTracks().forEach((track) => track.stop());
  if (state.recognition && state.listening) state.recognition.stop();
  if ("speechSynthesis" in window) window.speechSynthesis.cancel();
});
