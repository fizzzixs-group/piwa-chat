# Piwa Chat 0.4-test / piwa-nano

Экспериментальная сборка поверх 0.3. Прочитайте report.txt и результаты до установки. Установленная ранее piwa-mini остаётся основой, диалоги и формат хранения не меняются. При первой установке потребуется интернет для загрузки базовой модели. Сборка использует тестовую подпись. Системная установка 0.3 поверх 0.4 может потребовать удаления приложения вместе с чатами.

## Адаптер

Используйте Python 3.12, torch 2.6 CPU, transformers 4.53.3 и gguf-py из llama.cpp b6000. Расположите исходные файлы Qwen/Qwen3-0.6B (config.json, tokenizer.json, tokenizer_config.json, model.safetensors) в q для повторного обучения через finetune.py. Входные примеры в data.txt. Для сборки из сохранённого состояния вызовите python adapter.py piwa-nano-1.pt nano.gguf .5 или используйте включённый nano.gguf. Это адаптер только для piwa-mini 0.2 с SHA-256 1e7337059cffb6b5499d878a17c0f77b1c91c5f8778e3df72644281b8541c331. Отдельно он не запускается.

Для теста на Linux соберите llama.cpp b6000 в /tmp/cpu в виде статических библиотек, затем запустите bash link.sh host. Положите базовую модель в piwa-mini.gguf и выполните ADAPTER=nano.gguf python test.py prompt.txt либо ADAPTER=nano.gguf python follow.py prompt.txt. Файлы в отчёте отражают отдельные проверки с разными настройками, включая старую версию движка. Для сравнения нужны предыдущие исходники 0.3.

## Сборка для Linux x86-64

Сборочные скрипты используют фиксированные пути в /tmp. Выполняйте в изолированной среде. Понадобятся Java 21, Python 3, Ninja, CMake и следующие распакованные зависимости.

- llama.cpp b6000 в /tmp/llama.cpp-b6000
- Android NDK r27c в /tmp/android-ndk-r27c
- Android SDK Platform 34 в /tmp/android-34 и Build Tools 34 в /tmp/android-14
- Eclipse JDT Core 3.32 в /tmp/ec/usr/share/java/eclipse-jdt-core.jar

Укажите путь к своему хранилищу подписей в KEYSTORE и передайте пароль через KS_PASSWORD. Не коммитьте ключи. Последовательно выполните bash native.sh, bash link.sh, bash compile.sh и bash package.sh.

## Лицензии

Код приложения распространяется по MIT. Для llama.cpp действует llama-LICENSE, для модели Qwen действует q/LICENSE. Изменения описаны в NOTICE.
