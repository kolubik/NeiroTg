# Безопасность / Security

Если вы нашли уязвимость (утечку данных, обход замка архива, выполнение чужого кода и т. п.), **не публикуйте её в открытом issue**. Сообщите приватно: вкладка **Security** этого репозитория → **Report a vulnerability**. Опишите шаги воспроизведения, версию и сборку NeiroTg, модель телефона и версию Android.

If you found a vulnerability, **do not open a public issue**. Report it privately: the repository's **Security** tab → **Report a vulnerability**, with steps to reproduce, the NeiroTg version and build, and the phone and Android version.

## Что NeiroTg хранит / What NeiroTg keeps

- Опубликованные APK не содержат ничьих ключей Telegram API. Свои api_id и api_hash пользователь вводит при первом запуске, они хранятся только на телефоне и уходят только в Telegram.
- Сохранённые удалённые и изменённые сообщения, их файлы, резервные копии и отчёты о сбоях хранятся только на телефоне. Никуда они не отправляются.
- Проверка обновлений делает один анонимный запрос к `api.github.com` и только в сборках из GitHub Actions. Её можно выключить.
- ИИ-модуль отправляет текст только выбранному вами провайдеру, с вашим ключом, и только после вашего согласия.
- Аналитика и отчёты о сбоях в Firebase выключены.
