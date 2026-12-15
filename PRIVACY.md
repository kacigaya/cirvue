# Privacy policy

This policy describes the Cirvue Android app. Cirvue has no accounts, ads, analytics, crash reporting, or Google Play services. Text recognition and object recognition run on your phone.

## Images

- Cirvue gets a screenshot from Android when you open it with the assistant gesture. If the app on screen blocks screenshots (`FLAG_SECURE`), Android gives Cirvue no image, and Cirvue shows a blocked screen.
- Camera frames and photos that you pick in the Android photo picker are used the same way. Cirvue has no access to your other photos.
- Cirvue keeps these images in memory only. It does not write them to storage, and it drops them when the search screen closes.
- Cirvue sends no image over the network.

## Data sent

- **Search:** when you search, Cirvue opens `https://duckduckgo.com/` in a browser tab with the search text in the address. The search text is the text that you selected, the text that Cirvue recognized, or the text that you typed. With "Review query before searching" turned on, you can edit the text before it goes to DuckDuckGo.
- **Model downloads:** when you download a recognition model, Android's download manager gets the model files from `huggingface.co`. Cirvue checks each file against a fixed SHA-256 checksum before it uses it. The request contains no data from you, but Hugging Face sees your IP address, as for any download.
- **Share:** "Search by image" opens the Android share sheet. Only the app that you pick gets read access to the selected part of the image. Cirvue serves it from memory and drops it at the next search or when the search screen closes.

## Data on your device

- One setting: "Review query before searching", on or off.
- Downloaded model files, in the app's private storage. Download IDs are kept while a download runs.
- When you tap Copy, the selected text goes to the Android clipboard.

Cirvue turns off Android backup and device transfer for all of its data.

## Permissions

- `INTERNET`: model downloads.
- `CAMERA`: search with the camera. The camera is optional.

Cirvue removes `ACCESS_NETWORK_STATE` and the ONNX Runtime telemetry provider from its manifest, and it pins ONNX Runtime to a version without telemetry.

## Contact

Report a privacy problem as described in [SECURITY.md](SECURITY.md).
