# Подпись релизов / Release signing

Android обновляет приложение «поверх» только если новая версия подписана **тем же ключом**. Поэтому для релизов нужен один постоянный ключ, хранящийся в GitHub Secrets (в репозиторий его класть **нельзя**).

## Один раз: добавить 4 секрета
Repo → Settings → Secrets and variables → Actions → New repository secret:

| Имя | Значение |
|---|---|
| `KEYSTORE_BASE64` | содержимое keystore в base64 (одной строкой) |
| `KEYSTORE_PASSWORD` | пароль хранилища |
| `KEY_ALIAS` | алиас ключа (`autoclicker`) |
| `KEY_PASSWORD` | пароль ключа (совпадает с паролем хранилища) |

После этого workflow **Release APK** собирает подписанный `assembleRelease`. Без секретов он собирает `assembleDebug` (работает, но без возможности обновления поверх старой установки).

## Свой ключ с нуля
```bash
keytool -genkeypair -v -keystore release.jks -alias autoclicker \
  -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 release.jks    # → значение для KEYSTORE_BASE64
```
**Сохраните `release.jks` и пароли в надёжном месте.** Потеряете ключ — пользователям придётся удалить приложение и поставить заново.

## Выпуск версии
- Вручную: Actions → Release APK → Run workflow (можно указать версию).
- Тегом: `git tag v1.2.0 && git push origin v1.2.0`.
