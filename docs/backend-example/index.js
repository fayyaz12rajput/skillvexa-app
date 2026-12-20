// Skillvexa AI Tutor backend proxy example (Firebase Cloud Function, 2nd gen).
// Deploy separately; set AI_API_KEY as a server secret, NEVER in the app.
// npm i firebase-functions ; firebase functions:secrets:set AI_API_KEY
const { onRequest } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");
const AI_API_KEY = defineSecret("AI_API_KEY");

exports.aiTutor = onRequest({ secrets: [AI_API_KEY], cors: true }, async (req, res) => {
  if (req.method !== "POST") return res.status(405).json({ error: "POST only" });
  const { question, courseTitle, channel, videoTitle } = req.body || {};
  if (!question) return res.status(400).json({ error: "question required" });
  const prompt =
    `You are Skillvexa AI Tutor. Answer simply (Urdu/English mix if user uses it), ` +
    `only about this course. Course: ${courseTitle || "-"} by ${channel || "-"} on YouTube. ` +
    `Current video: ${videoTitle || "-"}. Student question: ${question}`;
  // Example: Google Gemini API (key stays server-side).
  const r = await fetch(
    `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=${AI_API_KEY.value()}`,
    { method: "POST", headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ contents: [{ parts: [{ text: prompt }] }] }) });
  const data = await r.json();
  const answer = data?.candidates?.[0]?.content?.parts?.[0]?.text || "";
  if (!answer) return res.status(502).json({ error: "AI provider error" });
  res.json({ answer });
});
