# Проверка Marshmallow для Android

## Проверено 22 декабря 2026 года

Сборка debug использует HTTPS на стенде. Сценарии с записью данных выполнялись в отдельной временной сборке на Pixel 8 API 36 с локальным Spring Boot, PostgreSQL, SeaweedFS и Mailpit. Тестовые адреса относятся к домену example.invalid.

| Сценарий | Как проверяли |
|---|---|
| Регистрация, неверный и правильный код, вход, повторный запуск и выход | Эмулятор и Retrofit |
| Повторная отправка кода до истечения минуты | Retrofit, ожидается HTTP 400 |
| Профиль, смена пароля, отзыв токена и повторный вход | Retrofit, старый токен возвращает HTTP 401 |
| Просмотр и фильтрация приглашений | Эмулятор |
| Отзыв и принятие приглашения, назначение курьера | Retrofit |
| Товар за 520,50 ₽, клиент, выбор из справочника, адрес и две единицы в заказе | Эмулятор, итог 1 041 ₽ |
| Редактирование, конфликт версий, архивирование, 101 уникальный клиент | Retrofit |
| Загрузка PNG, сравнение скачанных байтов, удаление отдельного файла и отказ для привязанного | Retrofit |
| Предоплата, запрет удаления оплаченного заказа, удаление неоплаченного, самовывоз, отметка уведомления | Retrofit |
| Добавление в маршрут, снятие заказа и удаление новой доставки | Retrofit |
| Старт и завершение доставки, затем оплата владельцем | Обе роли на эмуляторе и Retrofit. При повторном открытии остаток равен нулю |

Дополнительно на эмуляторе прошли четыре проверки AndroidJUnitRunner. NavigationTest создаёт через FragmentFactory все 20 классов экранов по идентификаторам. Отдельно проверены создание строк для 12 адаптеров и восстановление всех трёх состояний фильтра приглашений через Parcel. Эти тесты не проверяют взаимодействие со всеми элементами экранов.

Итоговый прогон включал 15 обычных тестов и один интеграционный. Android Lint показал 0 ошибок и 220 предупреждений, включая 114 строк в разметке и 51 неиспользуемый ресурс.

Реальные звонки, отправка SMS и WhatsApp, системный выбор фото, физические устройства, другие версии Android и полный сценарий через публичный HTTPS не проверялись. Код подтверждения читался из изолированной тестовой БД. Получение письма внешним адресатом в этот прогон не входило.

## Повторный запуск

Обычная проверка из корня Android-проекта пропускает LocalWorkflowTest.

```bash
bash gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

Для полной проверки нужны Docker Compose, OpenSSL, Java и собранный JAR бэкенда. В отдельном терминале из корня Android-проекта укажите путь к JAR в BACKEND_JAR и запустите следующие команды. Используйте свободные порты и отдельный проект Compose с именем marshandroid. Временная база теряет данные при остановке.

```bash
export DB_PASSWORD="$(openssl rand -hex 24)" S3_SECRET_KEY="$(openssl rand -hex 24)"
export AUTHORIZATION_SIGNING_KEY="$(openssl rand -base64 48)"
export DB_URL=jdbc:postgresql://127.0.0.1:28432/postgres DB_USERNAME=postgres
export DB_MIGRATOR_USERNAME=postgres DB_MIGRATOR_PASSWORD="$DB_PASSWORD"
export S3_URL=http://127.0.0.1:28333 S3_EXTERNAL_URL=http://127.0.0.1:28333
export S3_ACCESS_KEY=androidtests S3_BUCKET_NAME=marsh-files
export MAIL_USERNAME=noreply@example.invalid MAIL_HOST=127.0.0.1 MAIL_PASSWORD=dummy
export MAIL_PORT=28025 SPRING_MAIL_PROTOCOL=smtp SERVER_ADDRESS=127.0.0.1 SERVER_PORT=28080
docker compose -f qa/compose.yaml -p marshandroid up -d
java -jar "${BACKEND_JAR:?Укажите путь к собранному JAR}"
```

После запуска Spring Boot выполните во втором терминале из корня Android-проекта. Флаг --rerun нужен для повторного выполнения после обычной проверки. Тест создаёт две учётные записи и тестовые данные на локальном API.

```bash
MARSH_LOCAL_WORKFLOW=1 bash gradlew :app:testDebugUnitTest --rerun :app:assembleDebug :app:lintDebug
```

Остановите локальный Spring Boot через Ctrl+C. В первом терминале удалите только временные ресурсы этого прогона.

```bash
docker compose -f qa/compose.yaml -p marshandroid down -v
```

Для проверки навигации соберите оба APK и укажите серийный номер тестового эмулятора в SERIAL. Команды установки выполняйте только в тестовом окружении.

```bash
bash gradlew :app:assembleDebug :app:assembleDebugAndroidTest
adb -s "$SERIAL" install -r app/build/outputs/apk/debug/app-debug.apk
adb -s "$SERIAL" install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s "$SERIAL" shell am instrument -w com.dzaitsev.marshmallow.test/androidx.test.runner.AndroidJUnitRunner
```

## Экраны тестового сценария

| Вход | Заказ | Приглашения |
|---|---|---|
| ![Вход](qa/screens/login.png) | ![Заказ](qa/screens/orders.png) | ![Приглашения](qa/screens/invites.png) |

| Вручение | Завершение доставки | Проверка оплаты |
|---|---|---|
| ![Маршрут](qa/screens/route.png) | ![Доставка](qa/screens/delivered.png) | ![Оплата](qa/screens/payment.png) |
