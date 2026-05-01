# MLCChat Lite

A minimal Android chat app scaffold for offline LLMs with [MLC LLM](https://llm.mlc.ai/).

What this project gives you:

- A small Compose UI for chat
- A backend adapter that talks to the generated MLC Android runtime when it is available
- A fallback UI state when the runtime has not been packaged yet
- A sample `mlc-package-config.json` for packaging one small model

## How this fits MLC LLM

The official Android SDK flow is:

1. Define the models in `mlc-package-config.json`
2. Run `mlc_llm package`
3. Build the Android app with the generated `dist/lib/mlc4j` module

The MLC docs describe the generated Android runtime layout and packaging flow:

- `mlc_llm package` creates `dist/lib/mlc4j` and `dist/bundle/mlc-app-config.json`
- `bundle_weight: true` keeps model weights offline on device
- `dist/lib/mlc4j` is the Gradle subproject the app should include

## Build flow

1. Install Android Studio, NDK, CMake, and Rust.
2. From this directory, run:

```bash
export MLC_LLM_SOURCE_DIR=/path/to/mlc-llm
mlc_llm package
```

3. Open `android/MLCChat` in Android Studio.
4. Run on a physical Android device.

## Notes

- The default model config uses a small Qwen3 model as a starting point.
- If the generated runtime exposes `ai.mlc.mlcllm.ChatModule`, the app will try to use it through reflection.
- If the runtime is missing, the UI still opens and shows a clear status message.

