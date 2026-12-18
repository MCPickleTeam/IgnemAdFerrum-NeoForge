# Ремесло: API

публічне тільки в `net.picklejar.ignemadferrum.api`.

## знання

- файл `data/<ns>/knowledge/<id>.json`, id знання `<ns>:<id>`
- `requires`: що треба знати раніше, без цього не видається
- `implies`: що дається разом

```json
{ "requires": [ "iaf:tools" ], "implies": [ "iaf:axe_head", "iaf:handle" ] }
```

- назва для гравця: ключ перекладу `knowledge.<ns>.<id>`
- `IafKnowledge.knows(player, id)`, `known(player)`: працює і на сервері, і на клієнті
- `IafKnowledge.grant(player, ids, source)`: єдина видача; повертає те, що вивчено зараз; повтор нічого не дає
- `IafKnowledge.revoke(player, id)`
- подія `IafEvents.KnowledgeGranted(player, id, source)` на кожне нове знання
- команди: `/iaf knowledge list|grant|revoke <гравець> [id]`, дозвіл `iaf.command.knowledge`
- знання зберігаються після смерті
