import { useEffect, useRef, useState } from "react";
import { getCallState, joinCall, leaveCall, leaveCallOnClose, sendCallSignal } from "../api.js";

// How often to check for the other person while connecting, and once connected
const FAST_POLL_MS = 1000;
const SLOW_POLL_MS = 2500;
// If the other browser doesn't answer an offer within this time, offer again
const OFFER_RETRY_MS = 15000;

const STATUS_TEXT = {
  mic: "Asking for your microphone...",
  joining: "Joining the call...",
  waiting: (name) => `Waiting for ${name} to join...`,
  connecting: (name) => `Connecting to ${name}...`,
  connected: (name) => `In a call with ${name}`,
  reconnecting: "Connection lost. Trying to reconnect...",
  left: (name) => `${name} left the call. You can wait here for them to rejoin.`,
};

// mm:ss
function clock(seconds) {
  const m = Math.floor(seconds / 60);
  const s = seconds % 60;
  return `${m}:${String(s).padStart(2, "0")}`;
}

/**
 * A voice call for one booked session.
 *
 * The audio goes directly between the two browsers (WebRTC) and is encrypted. Our server only
 * passes the short "signals" the browsers need to find each other. The therapist's browser
 * always starts the connection (sends the offer) and the patient's answers, so the two never
 * talk over each other.
 */
export default function CallPanel({ appointment, otherName, onClose }) {
  const [phase, setPhase] = useState("mic"); // mic | joining | waiting | connecting | connected | reconnecting | left | error
  const [error, setError] = useState("");
  const [muted, setMuted] = useState(false);
  const [seconds, setSeconds] = useState(0);
  const [name, setName] = useState(otherName);
  const audioRef = useRef(null);
  const streamRef = useRef(null); // my microphone
  const leaveRef = useRef(() => {});

  // Everything about the live call lives in this one effect, so it's set up and torn down together
  useEffect(() => {
    let stopped = false;
    let pollTimer = null;
    let offerTimer = null;
    let stream = null;
    let pc = null;
    let call = null;
    let lastSignalId = 0;
    let offeredFor = null; // the other person's connection id we last sent an offer to
    let pendingCandidates = [];
    let connected = false;

    const isOfferer = () => call?.role === "therapist";
    const show = (p) => !stopped && setPhase(p);

    function closePeer() {
      if (pc) {
        pc.onicecandidate = null;
        pc.ontrack = null;
        pc.onconnectionstatechange = null;
        pc.close();
        pc = null;
      }
      pendingCandidates = [];
      clearTimeout(offerTimer);
      connected = false;
    }

    function newPeer() {
      closePeer();
      const iceServers = (call.iceServers || []).map((s) => {
        const server = { urls: s.urls };
        if (s.username) server.username = s.username;
        if (s.credential) server.credential = s.credential;
        return server;
      });
      pc = new RTCPeerConnection({ iceServers });
      stream.getTracks().forEach((track) => pc.addTrack(track, stream));
      const thisPc = pc;
      // Network routes are only sent after our offer/answer has reached the server, so the other
      // browser always gets them in the right order
      const outbox = [];
      let ready = false;
      const sendCandidate = (c) => sendCallSignal(call.callId, "IceCandidate", c).catch(() => {});
      pc.onicecandidate = (e) => {
        if (!e.candidate || thisPc !== pc) return;
        const c = e.candidate.toJSON();
        if (ready) sendCandidate(c);
        else outbox.push(c);
      };
      thisPc.sendQueuedCandidates = () => {
        ready = true;
        outbox.splice(0).forEach(sendCandidate);
      };
      pc.ontrack = (e) => {
        if (audioRef.current) {
          audioRef.current.srcObject = e.streams[0];
          audioRef.current.play?.().catch(() => {});
        }
      };
      pc.onconnectionstatechange = () => {
        if (thisPc !== pc) return;
        const state = pc.connectionState;
        if (state === "connected") {
          connected = true;
          clearTimeout(offerTimer);
          show("connected");
        } else if (state === "disconnected") {
          show("reconnecting");
        } else if (state === "failed") {
          connected = false;
          show("reconnecting");
          if (isOfferer()) {
            offeredFor = null; // offer again on the next check
          }
        }
      };
      return pc;
    }

    async function sendOffer(forConnection) {
      offeredFor = forConnection;
      const peer = newPeer();
      show("connecting");
      const offer = await peer.createOffer();
      if (peer !== pc) return;
      await peer.setLocalDescription(offer);
      await sendCallSignal(call.callId, "Offer", { type: offer.type, sdp: offer.sdp });
      peer.sendQueuedCandidates();
      // No answer in time (the other browser may have reloaded): try again
      clearTimeout(offerTimer);
      offerTimer = setTimeout(() => {
        if (!connected && peer === pc) offeredFor = null;
      }, OFFER_RETRY_MS);
    }

    async function flushCandidates() {
      const queued = pendingCandidates;
      pendingCandidates = [];
      for (const c of queued) {
        await pc?.addIceCandidate(c).catch(() => {});
      }
    }

    async function handleSignal(signal) {
      let data = {};
      try {
        data = JSON.parse(signal.payload || "{}");
      } catch {
        return;
      }
      if (signal.type === "Offer" && !isOfferer()) {
        const early = pendingCandidates;
        const peer = newPeer(); // a new offer always means a fresh connection
        pendingCandidates = early;
        show("connecting");
        await peer.setRemoteDescription(data);
        await flushCandidates();
        const answer = await peer.createAnswer();
        if (peer !== pc) return;
        await peer.setLocalDescription(answer);
        await sendCallSignal(call.callId, "Answer", { type: answer.type, sdp: answer.sdp });
        peer.sendQueuedCandidates();
      } else if (signal.type === "Answer" && isOfferer()) {
        if (pc && pc.signalingState === "have-local-offer") {
          await pc.setRemoteDescription(data);
          await flushCandidates();
        }
      } else if (signal.type === "IceCandidate") {
        if (pc && pc.remoteDescription) {
          await pc.addIceCandidate(data).catch(() => {}); // may belong to an older connection
        } else {
          pendingCandidates.push(data);
        }
      } else if (signal.type === "Hangup") {
        closePeer();
        if (isOfferer()) offeredFor = null;
        show("left");
      }
    }

    async function poll() {
      if (stopped) return;
      try {
        const state = await getCallState(call.callId, lastSignalId);
        if (stopped) return;
        if (!state.meInCall) {
          // Joined from another tab or device: this one steps aside
          setError("You joined this call somewhere else, so it was closed here.");
          stop(false);
          setPhase("error");
          return;
        }
        for (const signal of state.signals) {
          lastSignalId = Math.max(lastSignalId, signal.id);
          await handleSignal(signal).catch(() => {});
        }
        if (!state.otherInCall && (pc || offeredFor !== null)) {
          // The other person left (or closed their browser)
          closePeer();
          offeredFor = null;
          show("left");
        } else if (isOfferer() && state.otherInCall && state.otherConnectionId !== offeredFor) {
          // They joined or rejoined: the therapist's browser starts a fresh connection
          await sendOffer(state.otherConnectionId).catch(() => { offeredFor = null; });
        } else if (!state.otherInCall && !pc) {
          setPhase((p) => (p === "left" ? p : "waiting"));
        }
      } catch (err) {
        if (err.status === 404 || err.status === 401) {
          setError(err.message);
          stop(false);
          setPhase("error");
          return;
        }
        // Network hiccup: keep trying
      }
      pollTimer = setTimeout(poll, connected ? SLOW_POLL_MS : FAST_POLL_MS);
    }

    function stop(tellServer) {
      if (stopped) return;
      stopped = true;
      clearTimeout(pollTimer);
      closePeer();
      stream?.getTracks().forEach((t) => t.stop());
      if (tellServer && call) {
        leaveCall(call.callId).catch(() => leaveCallOnClose(call.callId));
      }
      window.removeEventListener("pagehide", onPageHide);
    }

    function onPageHide() {
      if (call) leaveCallOnClose(call.callId);
      stop(false);
    }

    leaveRef.current = () => stop(true);
    window.addEventListener("pagehide", onPageHide);

    (async () => {
      try {
        if (!navigator.mediaDevices?.getUserMedia || typeof RTCPeerConnection === "undefined") {
          throw Object.assign(new Error("This browser can't make calls. Please try Chrome, Edge, Firefox or Safari."), { fatal: true });
        }
        try {
          stream = await navigator.mediaDevices.getUserMedia({ audio: true, video: false });
          streamRef.current = stream;
        } catch {
          throw Object.assign(new Error(
            "MindCare can't use your microphone. Allow microphone access for this site in your browser, then try again.",
          ), { fatal: true });
        }
        if (stopped) {
          stream.getTracks().forEach((t) => t.stop());
          return;
        }
        show("joining");
        call = await joinCall(appointment.id);
        if (stopped) {
          leaveCall(call.callId).catch(() => {});
          return;
        }
        setName(call.otherName || otherName);
        show(call.otherInCall ? "connecting" : "waiting");
        poll();
      } catch (err) {
        if (stopped) return;
        setError(err.message);
        stop(false);
        setPhase("error");
      }
    })();

    return () => stop(true);
  }, [appointment.id, otherName]);

  // Call timer
  useEffect(() => {
    if (phase !== "connected") return undefined;
    const timer = setInterval(() => setSeconds((s) => s + 1), 1000);
    return () => clearInterval(timer);
  }, [phase]);

  function toggleMute() {
    const next = !muted;
    streamRef.current?.getAudioTracks().forEach((t) => {
      t.enabled = !next; // a muted track sends silence
    });
    setMuted(next);
  }

  function hangUp() {
    leaveRef.current();
    onClose();
  }

  const statusText = typeof STATUS_TEXT[phase] === "function" ? STATUS_TEXT[phase](name) : STATUS_TEXT[phase];

  return (
    <section className="call-panel" aria-label={`Call with ${name}`}>
      <div className="call-head">
        <span className={`call-dot ${phase}`} aria-hidden="true" />
        <div className="call-title">
          <strong>Call with {name}</strong>
          <span className="call-status" role="status" aria-live="polite">
            {phase === "error" ? "Call ended" : statusText}
            {phase === "connected" && <> · {clock(seconds)}</>}
          </span>
        </div>
      </div>

      {error && <p className="error-text call-error" role="alert">{error}</p>}

      <audio ref={audioRef} autoPlay playsInline />

      <div className="call-actions">
        {phase !== "error" && (
          <button type="button" className={`button small ${muted ? "primary" : "outline"}`}
            aria-pressed={muted} onClick={toggleMute} disabled={phase === "mic"}>
            {muted ? "Unmute" : "Mute"}
          </button>
        )}
        <button type="button" className="button small crisis-solid" onClick={hangUp}>
          {phase === "error" ? "Close" : "Leave call"}
        </button>
      </div>
      <p className="call-note">Audio goes directly between you and {name}, encrypted. It is never recorded.</p>
    </section>
  );
}
