# Политика конфиденциальности VoiceBudget

Дата последнего обновления: 8 декабря 2026 г.

Это приложение разработано Kikai Developer ("мы", "разработчик"). Эта политика объясняет, какие данные обрабатывает приложение VoiceBudget ("приложение") и как они используются.

## Какие данные обрабатывает приложение

**Голосовой ввод.** Когда вы используете голосовой ввод для добавления транзакции, приложение передаёт аудио стандартному сервису распознавания речи, установленному на вашем устройстве (как правило, сервис Google). Приложение само не записывает и не сохраняет аудио на диск — оно используется только для разового преобразования речи в текст в момент произнесения. Обработка этого аудио сторонним сервисом распознавания речи регулируется политикой конфиденциальности производителя этого сервиса (например, Google), а не данной политикой. В настройках можно включить «Распознавать речь только на устройстве» — тогда при наличии офлайн-пакета распознавания аудио не покидает телефон.

**Финансовые данные.** Все транзакции, которые вы вводите (сумма, категория, описание, дата), а также настройки приложения (валюта, тема, язык) хранятся **только локально на вашем устройстве**, в локальной базе данных приложения. Эти данные никогда не передаются разработчику, на сервера приложения или каким-либо третьим лицам.

**Экспорт/импорт CSV.** Приложение позволяет экспортировать ваши транзакции в файл CSV или импортировать их из файла. Это действие выполняется только по вашей явной команде, и вы сами выбираете, куда сохранить или откуда взять файл (через стандартный системный диалог выбора файлов Android). Приложение не отправляет эти файлы куда-либо самостоятельно.

**Курсы валют.** Чтобы пересчитывать суммы между валютами, приложение периодически (и когда вы нажимаете «Обновить» в разделе курсов валют) загружает публичную таблицу курсов с сервиса open.er-api.com. Это обычный анонимный запрос (HTTPS GET) без каких-либо ваших данных: в нём не передаются транзакции, суммы, настройки или идентификаторы. Как и при любом обращении к сайту, сервис видит IP-адрес устройства; его обработка регулируется политикой конфиденциальности этого сервиса. Это единственный сетевой запрос, который выполняет приложение.

**PIN-код и биометрия.** Если вы включите защиту, PIN-код хранится на устройстве только в виде необратимого хэша с солью (PBKDF2); сам PIN нигде не сохраняется и никуда не передаётся. Биометрическая проверка выполняется системой Android — приложение не получает и не хранит ваши биометрические данные.

## Какие данные мы НЕ собираем

- Мы не собираем персональные данные, идентификаторы устройства или местоположение.
- Мы не используем аналитику, рекламные SDK или сервисы отслеживания.
- Мы не используем учётные записи пользователей — приложение работает без регистрации и входа.
- Мы не передаём какие-либо данные третьим лицам и не продаём данные.

## Разрешения приложения

**Запись аудио (RECORD_AUDIO).** Используется исключительно во время активной сессии голосового ввода, чтобы передать аудио системному распознавателю речи. Без этого разрешения голосовой ввод недоступен, но все остальные функции приложения работают как обычно.

**Интернет (INTERNET, ACCESS_NETWORK_STATE).** Только для загрузки курсов валют, как описано выше.

**Уведомления (POST_NOTIFICATIONS).** Для напоминаний о вводе расходов и предупреждений о лимитах по категориям. Можно отключить в настройках системы.

**Биометрия (USE_BIOMETRIC).** Только для разблокировки приложения отпечатком пальца или лицом, если вы включили эту функцию.

## Хранение и удаление данных

Все данные хранятся локально на вашем устройстве до тех пор, пока вы не удалите их вручную (кнопка "Очистить все данные" в настройках приложения) или не удалите само приложение. Удаление приложения полностью удаляет все связанные с ним данные с устройства. Данные приложения не попадают в облачную резервную копию Android (аккаунт Google). При прямом переносе данных со старого телефона на новый база данных переносится вместе с настройками и PIN-кодом, поэтому остаётся защищённой. Чтобы перенести данные иначе, используйте экспорт в приложении.

## Дети

Приложение не предназначено для детей младше 13 лет и не собирает данные, направленные на эту аудиторию.

## Изменения в этой политике

Мы можем обновлять эту политику при изменении функциональности приложения. Актуальная версия всегда доступна по той же ссылке, что указана в карточке приложения в Google Play.

## Контакты

По вопросам, связанным с данной политикой, пишите: kikai44422@gmail.com

---

# VoiceBudget Privacy Policy

Last updated: December 8, 2026

This application is developed by Kikai Developer ("we", "the developer"). This policy explains what data the VoiceBudget app ("the app") processes and how it is used.

## What data the app processes

**Voice input.** When you use voice input to add a transaction, the app sends the audio to the default speech recognition service installed on your device (typically a Google service). The app itself does not record or store audio to disk — it is used only for a one-time speech-to-text conversion at the moment you speak. Processing of this audio by the third-party speech recognition service is governed by that provider's own privacy policy (e.g. Google's), not this one. You can turn on "Recognize speech on device only" in Settings — then, with an offline speech pack installed, audio never leaves the phone.

**Financial data.** All transactions you enter (amount, category, description, date) and app settings (currency, theme, language) are stored **only locally on your device**, in the app's local database. This data is never transmitted to the developer, to any app server, or to any third party.

**CSV export/import.** The app lets you export your transactions to a CSV file or import them from one. This only happens when you explicitly trigger it, and you choose where to save or read the file via the standard Android file picker. The app does not send these files anywhere on its own.

**Exchange rates.** To convert amounts between currencies, the app periodically (and when you tap "Refresh" in the exchange-rate section) downloads a public exchange-rate table from open.er-api.com. This is a plain anonymous request (HTTPS GET) that contains none of your data: no transactions, amounts, settings or identifiers are sent. As with any website request, the service sees your device's IP address; its handling is governed by that service's privacy policy. This is the only network request the app makes.

**PIN and biometrics.** If you enable app lock, your PIN is stored on the device only as an irreversible salted hash (PBKDF2); the PIN itself is never stored or transmitted. Biometric checks are performed by Android — the app never receives or stores your biometric data.

## What we do NOT collect

- We do not collect personal data, device identifiers, or location.
- We do not use analytics, advertising SDKs, or tracking services.
- We do not use user accounts — the app works without sign-up or sign-in.
- We do not share or sell any data to third parties.

## App permissions

**Record Audio (RECORD_AUDIO).** Used only during an active voice-input session, to pass audio to the system's speech recognizer. Without this permission, voice input is unavailable, but all other app features work normally.

**Internet (INTERNET, ACCESS_NETWORK_STATE).** Only to download exchange rates, as described above.

**Notifications (POST_NOTIFICATIONS).** For expense-entry reminders and category budget-limit alerts. You can turn them off in system settings.

**Biometrics (USE_BIOMETRIC).** Only to unlock the app with fingerprint or face, if you enable it.

## Data retention and deletion

All data is stored locally on your device until you delete it manually (the "Clear all data" button in app settings) or uninstall the app. Uninstalling the app removes all associated data from the device. App data is not included in Android cloud backup (your Google account). When you transfer data directly from an old phone to a new one, the database moves together with the settings and PIN, so it stays protected. To move data any other way, use the export feature in the app.

## Children

The app is not directed at children under 13 and does not knowingly collect data from this audience.

## Changes to this policy

We may update this policy as the app's functionality changes. The current version will always be available at the same link listed on the app's Google Play store listing.

## Contact

For questions about this policy, contact: kikai44422@gmail.com
