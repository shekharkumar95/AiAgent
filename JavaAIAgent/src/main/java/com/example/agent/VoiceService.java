package com.example.agent;

public class VoiceService {

    private boolean enabled = false;

    public VoiceService() {
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void speak(String text) {
        if (!enabled)
            return;
        // Remove markdown or special characters that might sound weird
        String cleanText = text.replaceAll("\\*\\*", "").replaceAll("\\[\\[.*?\\]\\]", "").trim();

        if (cleanText.isEmpty())
            return;

        // Run in a separate thread to not block the main loop
        new Thread(() -> {
            try {
                // Use PowerShell to call SAPI (Speech API)
                // We try for a female voice but fall back safely to system default for other
                // languages
                String command = String.format(
                        "Add-Type -AssemblyName System.Speech; " +
                                "$speak = New-Object System.Speech.Synthesis.SpeechSynthesizer; " +
                                "try { $speak.SelectVoiceByHints([System.Speech.Synthesis.VoiceGender]::Female) } catch { } "
                                +
                                "$speak.Speak('%s')",
                        cleanText.replace("'", "''"));

                ProcessBuilder pb = new ProcessBuilder("powershell", "-Command", command);
                pb.start().waitFor();

            } catch (Exception e) {
                System.err.println("[VoiceError] " + e.getMessage());
            }
        }).start();
    }
}
