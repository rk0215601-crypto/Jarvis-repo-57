# Jarvis Android — 30-feature roadmap

This is the implementation checklist for the original Jarvis app in this repository.
A checked item means implemented and tested; unchecked items are planned, not yet available.

## AI assistant
- [x] 01. Gemini AI chat (REST API integration added; requires user API key and device test)
- [ ] 02. Voice-to-voice conversation (speech input + Hindi TTS reply code added; device test pending)
- [ ] 03. Hindi language support
- [ ] 04. English language support
- [ ] 05. Multi-language support
- [ ] 06. Context-aware conversations
- [ ] 07. Persistent chat history
- [ ] 08. New chat
- [ ] 09. Streaming AI responses
- [ ] 10. Copy AI response

## Voice
- [ ] 11. Android speech recognition (Hindi speech input intent + runtime permission code added; device test pending)
- [ ] 12. Hindi text-to-speech (Android TTS hi-IN code added; device test pending)
- [ ] 13. English text-to-speech
- [ ] 14. Continuous listening mode
- [ ] 15. Stop speaking (stop control added; device test pending)
- [ ] 16. Barge-in (stop speech when the user starts speaking)
- [ ] 17. Microphone/listening/thinking/speaking status (listening/thinking indicators added; device test pending)

## Android and local data
- [ ] 18. User-enabled background assistant service
- [ ] 19. Notification controls
- [ ] 20. Runtime permission handling
- [ ] 21. Network connection status
- [ ] 22. Local conversation memory
- [x] 23. App settings (Gemini API key settings added)

## Interface
- [x] 24. ChatGPT-inspired chat interface (initial UI)
- [ ] 25. Dark and light themes
- [ ] 26. Animated Jarvis orb
- [ ] 27. Typing/thinking indicator
- [ ] 28. Edit user messages
- [ ] 29. Clear conversation
- [ ] 30. Copy/share message actions

## Build and security notes
- API credentials must be entered by the app owner and stored locally; never commit API keys or tokens.
- Microphone and background operation must be opt-in and use Android permission/notification requirements.
- Features are not complete merely because they appear in this checklist. Update checkboxes only after implementation and a successful Android build/test.
- Suggested delivery order: settings + local storage, Gemini chat, voice recognition/TTS, conversation controls, then background service and UI polish.
