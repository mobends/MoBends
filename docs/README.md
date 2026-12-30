# Mo' Bends — Technical Docs

These docs describe the mod on `main` (the modern versions, `src/`), the engine (`core/`) and the
asset formats, which every version shares. The 1.12.2 mod lives on the `forge-1.12` branch, and the
1.8.9 mod, ported from it, on `forge-1.8.9`; where a doc still describes a 1.12.2 detail, that
branch's code is what it means.

| Doc | Contents |
|-----|---------|
| [overview.md](overview.md) | Gradle modules, package layout, module system, addon extension point |
| [animation.md](animation.md) | The KUMO runtime: subjects, animators, poses, the per-frame pipeline |
| [addons.md](addons.md) | For other mods: adding mobs, layers, components, drivers and KUMO operations in Java (modern versions) |
| [content.md](content.md) | Entity types, extensions, model definitions, and what resource packs may do |
| [rendering.md](rendering.md) | How bent models are drawn (Mixins on the modern versions, Forge events on 1.12.2), mutation model, skeleton/model parts |
| [testing.md](testing.md) | The animation lab, golden traces, and where animators deliberately differ from them |
| [server-networking.md](server-networking.md) | Server-enforced rules, message protocol |
| [api-communication.md](api-communication.md) | Analytics, cosmetics, asset download endpoints |
| [configuration.md](configuration.md) | Config files and their schemas |

The formats themselves (animators, clips, model definitions, types, extensions), and the players' and
servers' settings, are in [guide/](guide/), which mobends.com shows as its docs. **It is the spec**: a
pull request that changes a format or a setting changes its page there too.

| Guide | Contents |
|-------|---------|
| [guide/kumo/reference](guide/kumo/reference/) | The KUMO formats, page by page. Start with [conventions.md](guide/kumo/reference/conventions.md) |
| [guide/kumo/tutorials](guide/kumo/tutorials/) | For pack authors, from [a first extension](guide/kumo/tutorials/first-extension.md) on |
| [guide/configuration](guide/configuration/) | For [players](guide/configuration/client.md) and [servers](guide/configuration/server.md) |

The guide's pages start with what the site needs to list them: `title`, `description`, `section`,
`order`, and `devOnly: true` for a page mobends.com doesn't show yet. Link between them with relative
`.md` links, which work here and there. `.github/scripts/check-docs.py` checks the links.
