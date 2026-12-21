# Schematic Book (`schematiccabook`)

[Read in English](README.md)

Mod **client-side** para **Minecraft 26.2 (Fabric)** que integra a *Material List* do **Litematica** com um **Livro e Pena (*Book and Quill*)** do inventário, transformando-o em uma prancheta interativa estilo *Create* — 100% compatível com servidores multiplayer vanilla.

## Como funciona

1. Abra a tela de **Material List** de qualquer schematic no Litematica tendo um **Livro e Pena** (`writable_book`) no inventário.
2. Clique no botão **"Para Livro"** (*To Book*). O mod formata os itens faltantes (ou totais) com o cabeçalho `[LITEMATICA]`, ID interno do item, quantidade total e cálculo de packs (`▣`), salvando via pacote padrão do Minecraft (`ServerboundEditBookPacket`).
3. Ao abrir o livro com o botão direito, o mod intercepta a tela padrão e exibe a **Prancheta (`ClipboardScreen`)** com:
   - Ícone real de cada item, nome completo traduzido, total (`x138`) e packs (`2▣ +10`).
   - Checkboxes clicáveis (`[ ]` ↔ `[x]`) que atualizam o livro automaticamente.
   - Botões laterais para **avançar/voltar página**, **limpar itens marcados** e **abrir modo texto puro** para edição manual.
4. Jogadores sem o mod ou em servidores vanilla continuam vendo o livro normalmente como uma checklist de texto legível e editável.

## Requisitos

- Minecraft `26.2`
- Fabric Loader `>= 0.20.0`
- Fabric API
- MaLiLib
- Litematica

## Histórico de Versões

- **v1.1.0** — Ordenação sincronizada com o Litematica (`MaterialListSorter`): os itens exportados para o livro agora seguem exatamente a coluna e direção de ordenação escolhidas na *Material List* (Total, Faltando, Disponível ou Nome).
- **v1.0.21** — Novo layout estilo livro: substituiu a moldura de prancheta por um visual clássico de livro do Minecraft (capa de couro, lombada encadernada, bordas de páginas empilhadas, marcador de fita e cabeçalho interno), mantendo o mesmo tamanho espaçoso da interface.
- **v1.0.2** — Funcionamento completo: correção do crash (`NullPointerException` no foco inicial) ao interceptar o `BookEditScreen`, deixando a prancheta interativa totalmente funcional.
- **v1.0.1** — Implementação do *translator*/suporte multilíngue (`en_us` e `pt_br`), parser por ID de item (`MaterialListParser`) e interface visual estilo prancheta (`ClipboardScreen`).
- **v1.0.0** — Versão inicial somente texto: exportação da *Material List* do Litematica para o *Book and Quill* em formato de checklist em texto puro compatível com vanilla.
