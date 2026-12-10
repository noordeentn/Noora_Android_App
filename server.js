import express from "express";
import OpenAI from "openai";

const app = express();
app.use(express.json({ limit: "32kb" }));

const apiKey = process.env.OPENAI_API_KEY;
if (!apiKey) {
  console.error("Missing OPENAI_API_KEY environment variable.");
  process.exit(1);
}
const client = new OpenAI({ apiKey });

app.get("/health", (_req, res) => res.json({ ok: true, service: "NOORA backend" }));

app.post("/chat", async (req, res) => {
  try {
    const message = typeof req.body?.message === "string" ? req.body.message.trim() : "";
    const language = typeof req.body?.language === "string" ? req.body.language : "auto";
    if (!message) return res.status(400).json({ error: "message is required" });
    if (message.length > 6000) return res.status(413).json({ error: "message is too long" });

    const response = await client.responses.create({
      model: process.env.OPENAI_MODEL || "gpt-4.1-mini",
      instructions: [
        "You are NOORA, a helpful multilingual personal voice assistant.",
        "Reply naturally and concisely in the user's language. If a language tag is provided, use it as a hint.",
        "Do not claim to have opened apps, read emails, sent messages, changed settings, or performed device actions.",
        "This endpoint only supports conversation. Device and account actions require separate Android permissions, integrations, and user confirmation."
      ].join(" "),
      input: `Preferred language tag: ${language}\nUser: ${message}`
    });
    res.json({ reply: response.output_text || "I couldn't formulate a response." });
  } catch (error) {
    console.error("NOORA request failed:", error?.message || error);
    res.status(500).json({ error: "NOORA could not process the request." });
  }
});

const port = Number(process.env.PORT || 8080);
app.listen(port, "0.0.0.0", () => console.log(`NOORA backend listening on ${port}`));
