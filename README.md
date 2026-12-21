# Schematic Book (`schematiccabook`)

[Leia em Português (pt-BR)](README.pt-br.md)

A **client-side** mod for **Minecraft 26.2 (Fabric)** that integrates **Litematica's Material List** with a **Book and Quill (`writable_book`)** in your inventory, turning it into an interactive *Create*-style clipboard — 100% compatible with vanilla multiplayer servers.

## How it works

1. Open the **Material List** screen for any schematic in Litematica while having a **Book and Quill** (`writable_book`) in your inventory.
2. Click the **"To Book"** button. The mod formats the missing (or total) items with the `[LITEMATICA]` header, internal item ID, total count, and stack breakdown (`▣`), saving via the standard vanilla packet (`ServerboundEditBookPacket`).
3. When right-clicking the book, the mod intercepts the default screen and opens the **Clipboard (`ClipboardScreen`)** featuring:
   - Real item icons, full localized item names, total count (`x138`), and stack count (`2▣ +10`).
   - Clickable checkboxes (`[ ]` ↔ `[x]`) that automatically update the book.
   - Side buttons to **turn pages**, **clear checked items**, and **open plain text mode** for manual editing.
4. Players without the mod or on vanilla servers still see the book as a readable, editable plain-text checklist.

## Requirements

- Minecraft `26.2`
- Fabric Loader `>= 0.20.0`
- Fabric API
- MaLiLib
- Litematica

## Version History

- **v1.1.0** — Synchronized sorting with Litematica (`MaterialListSorter`): exported book items now match the exact sort column and direction selected in the Material List (Total, Missing, Available, or Name).
- **v1.0.21** — Book-style UI redesign: replaced the clipboard frame with a classic Minecraft book layout (leather cover, spine binding, stacked page edges, ribbon bookmark, and in-page header) while keeping the same spacious checklist dimensions.
- **v1.0.2** — Fully working release: fixed the initial-focus crash (`NullPointerException`) when intercepting `BookEditScreen`, making the interactive clipboard fully functional.
- **v1.0.1** — Added translator/multilingual support (`en_us` and `pt_br`), item-ID parser (`MaterialListParser`), and the Create-style clipboard UI (`ClipboardScreen`).
- **v1.0.0** — Initial text-only release: exports Litematica's Material List to a Book and Quill as a vanilla-compatible plain-text checklist.
