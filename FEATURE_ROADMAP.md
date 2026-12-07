# Jarvis Android — 30-feature roadmap

A checked item means implementation code is present. Device-dependent features still require testing on a physical Android device before being called fully verified.

## AI assistant
- [x] 01. Gemini AI chat (REST API integration; requires user API key)
- [x] 02. Voice-to-voice conversation (Gemini Live bidirectional audio: microphone PCM input and streamed audio output; user-started session; device test pending)
- [x] 03. Hindi language support (Hindi speech recognition, Hindi TTS selection, and Hindi Gemini response preference; device test pending)
- [x] 04. English language support (English speech recognition, English TTS selection, and English Gemini response preference; device test pending)
- [x] 05. Multi-language support (Hindi, English, Bengali, Spanish, French, German, Japanese, Arabic, plus Auto language detection; device language packs required)
- [x] 06. Context-aware conversations (up to 30 recent chat messages plus relevant locally saved Jarvis memories are passed as context to Gemini)
- [ ] 07. Persistent chat history
- [ ] 08. New chat
- [ ] 09. Streaming AI responses
- [ ] 10. Copy AI response

## Voice
- [ ] 11. Android speech recognition (Hindi speech input intent; device test pending)
- [ ] 12. Hindi text-to-speech (Android TTS hi-IN; device test pending)
- [ ] 13. English text-to-speech
- [ ] 14. Continuous listening mode (Gemini Live session is user-started and remains active until stopped)
- [ ] 15. Stop speaking (stop control; device test pending)
- [ ] 16. Barge-in (Gemini Live interruption handling is present; device test pending)
- [ ] 17. Microphone/listening/thinking/speaking status (status indicators present; device test pending)

## Android and local data
- [ ] 18. User-enabled background assistant service
- [ ] 19. Notification controls
- [ ] 20. Runtime permission handling
- [ ] 21. Network connection status
- [ ] 22. Local conversation memory
- [x] 23. App settings (Gemini API key settings)

## Interface
- [x] 24. ChatGPT-inspired chat interface (initial UI)
- [ ] 25. Dark and light themes
- [ ] 26. Animated Jarvis orb
- [ ] 27. Typing/thinking indicator
- [ ] 28. Edit user messages
- [ ] 29. Clear conversation
- [ ] 30. Copy/share message actions

## Language selection
- Select Auto, Hindi, English, Bengali, Spanish, French, German, Japanese, or Arabic from the language picker.
- Auto mode asks Gemini to detect the latest user message language and answer in that language; speech recognition/TTS use the device default locale in Auto mode.
- Context-aware replies use up to 30 recent messages and locally saved Jarvis memories when relevant.
- Open the top-left menu and tap `Language: Hindi` / `Language: English` to switch the preferred language.
- The preference is saved on-device and applies to speech recognition, Android text-to-speech, Gemini text replies, and newly started Gemini Live sessions.
- Android must have the selected speech/TTS language installed and supported; device testing is still required.

## Voice-to-voice usage
1. Add a Gemini API key in Jarvis → menu → Settings.
2. Tap the menu → Voice mode. Grant microphone permission when Android asks.
3. Speak naturally; Gemini Live returns spoken audio and transcript status.
4. Select Stop Live Voice in the menu to end microphone capture and playback.

The Live Voice session runs only while the user explicitly starts it in the foreground. It needs an internet connection and a Gemini API key. The current implementation uses the Gemini Live audio model configured in `GeminiLiveVoiceSession.kt`; confirm model availability and test microphone routing, playback, interruption, and stop behavior on a real device.

## Build and security notes
- API credentials must be entered by the app owner and stored locally; never commit API keys or tokens.
- Microphone and background operation must be opt-in and follow Android permission/notification requirements.
- A checked item indicates implementation code is present, not that every device has been tested.
