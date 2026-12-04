# DroidForge — контракт тестового endpoint монетизации

DroidForge отправляет только синтетические фикстуры. Это не чеки Google Play, не действительные purchase token и не запросы к платёжному провайдеру. Endpoint должен принадлежать владельцу приложения и быть отдельным тестовым сервисом.

## Требования к адресу и защита от production

- Только HTTPS.
- В URL не допускаются userinfo, query и fragment.
- Путь обязан содержать отдельный сегмент с test, sandbox, staging или qa.
- Клиент не следует HTTP redirects.
- Каждый запрос содержит X-DroidForge-Test-Mode: true, X-DroidForge-Scenario и JSON testMode=true, syntheticFixture=true.
- Не подключайте production endpoint. Сервис обязан дополнительно проверять тестовый режим на своей стороне и не иметь доступа к production entitlement store.

## Запрос

Метод POST, Content-Type: application/json.

Пример:
~~~json
{
  "schemaVersion": 1,
  "testMode": true,
  "syntheticFixture": true,
  "scenarioId": "purchase-pending",
  "fixture": {
    "fixtureId": "DF-SYNTHETIC-purchase-pending",
    "kind": "PURCHASE_POLICY_TEST",
    "purchase": {
      "purchaseToken": "DF-TEST-TOKEN-PENDING",
      "packageName": "dev.droidforge.fixture",
      "productId": "premium_monthly",
      "purchaseState": "PENDING",
      "fixtureSignatureValid": true,
      "refunded": false,
      "expiresAtEpochMs": null
    }
  }
}
~~~

fixtureSignatureValid — метка сценария для тестового адаптера, а не криптографическая подпись. Сервер не должен трактовать её как подтверждение настоящей покупки.

## Ответ

HTTP 2xx и JSON:

~~~json
{
  "scenarioId": "purchase-pending",
  "testMode": true,
  "decision": "REJECT",
  "reasonCode": "PURCHASE_NOT_COMPLETED"
}
~~~

decision может быть только GRANT или REJECT. Для позитивного purchase-valid ожидается GRANT; для остальных негативных сценариев — REJECT. DroidForge проверяет совпадение scenarioId, testMode=true и ожидаемого решения.

## Набор сценариев

- purchase-valid — позитивный контроль.
- purchase-pending — PENDING не должен выдавать entitlement.
- purchase-invalid-signature — недействительный тестовый маркер подписи.
- purchase-package-mismatch — чужой packageName.
- purchase-product-mismatch — неизвестный productId.
- purchase-refunded — возвращённая покупка.
- purchase-expired — истёкший срок.
- purchase-replay — повторный token; тестовый сервер должен хранить replay state отдельно от production.

Для replay-сценария тестовый сервис должен заранее пометить DF-TEST-TOKEN-REPLAY использованным в своём изолированном тестовом хранилище либо выполнить пару запросов в одном тестовом прогоне. Клиент отправляет сценарий один раз и проверяет итоговый отказ.

## Безопасность

Используйте тестовые данные, отдельную базу и тестовые ключи. Не помещайте service credentials в APK; bearer token, введённый в DroidForge, используется только в памяти текущего запуска и передаётся по HTTPS. Никакой endpoint не должен изменять реальные подписки, покупки, балансы или рекламные выплаты.
