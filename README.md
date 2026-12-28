<p align="center">
  <img src="assets/arcadia8-banner-rounded.svg" alt="Banner do Arcadia 8 com bordas arredondadas" width="640">
</p>

# Arcadia 8

**Arcadia 8** é um aplicativo independente de jogos retrô para Android TV. Ele organiza ROMs locais em uma biblioteca e executa jogos de **Nintendo Entertainment System (NES)**, **Game Boy Advance (GBA)** e **Super Nintendo (SNES)** por meio do LibretroDroid e de núcleos Libretro.

O projeto foi desenvolvido com foco em televisores e dispositivos Android de recursos limitados. A interface funciona em orientação horizontal e exige suporte a OpenGL ES 2.0.

Versão atual: **v1.0.5**. Consulte as [notas da versão](RELEASE_NOTES.md) ou acesse a [release no GitHub](https://github.com/MissionBreak56/Arcadia-8/releases/tag/v1.0.5) para baixar o APK e conferir o SHA-256.

| Informação | Valor |
| --- | --- |
| Nome do aplicativo | Arcadia 8 |
| Identificador Android | `com.arcadia8.tv` |
| Versão definida no código | `1.0.5` |
| Código da versão | `11` |
| Android mínimo | Android 8.0 (API 26) |
| Android SDK de destino | API 28 |
| Android SDK de compilação | API 34 |
| Java / JVM de destino | 17 |
| Arquiteturas nativas | `armeabi-v7a` e `arm64-v8a` |
| Licença do projeto | GNU GPL v3.0 |

## Índice

- [Versões e downloads](#versões-e-downloads)
- [Recursos](#recursos)
- [Sistemas e formatos compatíveis](#sistemas-e-formatos-compatíveis)
- [Biblioteca de jogos](#biblioteca-de-jogos)
- [Importação e gerenciamento de ROMs](#importação-e-gerenciamento-de-roms)
- [Capas e informações dos jogos](#capas-e-informações-dos-jogos)
- [Controles](#controles)
- [Emulação, imagem e salvamentos](#emulação-imagem-e-salvamentos)
- [Armazenamento de dados](#armazenamento-de-dados)
- [Compatibilidade e limitações](#compatibilidade-e-limitações)
- [Arquitetura do projeto](#arquitetura-do-projeto)
- [Compilação](#compilação)
- [Assinatura e verificação do APK](#assinatura-e-verificação-do-apk)
- [Testes registrados](#testes-registrados)
- [Projeto original, créditos e licenças](#projeto-original-créditos-e-licenças)

## Versões e downloads

A versão mais recente deste repositório é **Arcadia 8 v1.0.5** (`versionCode 11`). Os arquivos oficiais desta versão estão na [página de releases](https://github.com/MissionBreak56/Arcadia-8/releases/tag/v1.0.5):

- [APK Android Release](https://github.com/MissionBreak56/Arcadia-8/releases/download/v1.0.5/Arcadia.8-release.apk)
- [Arquivo SHA256SUMS.txt](https://github.com/MissionBreak56/Arcadia-8/releases/download/v1.0.5/SHA256SUMS.txt)
- [Histórico completo de versões](RELEASE_NOTES.md)

O GitHub Actions prepara os núcleos nativos, compila o APK Release, executa os testes e o Android Lint e verifica o certificado antes de publicar uma tag `v*`. A assinatura utiliza a chave permanente configurada nos Secrets do repositório. Instalações antigas assinadas com a chave debug podem exigir desinstalação para trocar de assinatura. Exporte os saves antes de desinstalar e restaure-os depois.

## Recursos

- Biblioteca visual com destaque para o jogo selecionado.
- Prateleiras separadas para **Continuar**, **NES**, **Game Boy Advance**, **Super Nintendo** e **Favoritos**. Prateleiras sem jogos não são exibidas.
- Importação de ROMs individuais e de arquivos ZIP.
- Navegação por pastas do armazenamento compartilhado e acesso direto à pasta Downloads no explorador.
- Identificação de ROMs duplicadas por hash SHA-256.
- Busca de capas, títulos e descrições por meio da API da Wikipedia.
- Perfis de controles independentes para NES, GBA e SNES.
- Suporte de entrada para controles e direcional analógico.
- Até quatro portas de controle no código do reprodutor, conforme o suporte do dispositivo, do núcleo e do jogo.
- Três espaços de salvamento manual por jogo, salvamento automático e dados de bateria (SRAM).
- Opções de proporção de imagem para NES e filtros de imagem nítido ou suave.
- Núcleos nativos para dispositivos Android de 32 e 64 bits.
- Integração com RetroAchievements para NES, GBA e SNES, com login, identificação de ROMs, progresso e lista de conquistas.
- Token de sessão protegido com AES-GCM e Android Keystore; a senha não é armazenada.
- Modo Casual; o modo Hardcore permanece desativado para preservar a compatibilidade com savestates e retomada de jogos.

### RetroAchievements

A integração utiliza `rcheevos` v12.5.0 e o cliente oficial `rc_client`, ligado ao mapa de memória e ao ciclo de emulação dos três sistemas. O usuário pode conectar a conta, consultar conjuntos e progresso e abrir a lista de conquistas pelo menu durante a partida. O token de sessão é cifrado com AES-GCM usando o Android Keystore; a senha não é persistida. O modo Hardcore fica desativado. O aviso OSD está implementado, mas o desbloqueio real e a notificação ponta a ponta ainda não foram validados nesta versão.

## Sistemas e formatos compatíveis

| Sistema | Núcleo Libretro | Extensões aceitas | Biblioteca nativa |
| --- | --- | --- | --- |
| Nintendo Entertainment System (NES) | FCEUmm | `.nes` | `libfceumm_libretro_android.so` |
| Game Boy Advance (GBA) | mGBA | `.gba` | `libmgba_libretro_android.so` |
| Super Nintendo (SNES) | Snes9x | `.sfc`, `.smc` | `libsnes9x_libretro_android.so` |

O aplicativo usa o [LibretroDroid](https://github.com/Swordfish90/LibretroDroid) como integração Android para executar os núcleos.

Os arquivos dos núcleos não são mantidos no repositório. O script `app/cores/fetch-cores.sh` baixa as bibliotecas para as arquiteturas `armeabi-v7a` e `arm64-v8a` durante a preparação da compilação.

## Configurações

A biblioteca oferece acesso a **Adicionar jogos** e **Configurações**. A tela de configurações reúne controles, backup de saves, busca de capas e dados e a conta RetroAchievements. Use Voltar para retornar à biblioteca.

### Editar informações de um jogo

Na biblioteca, selecione um jogo e pressione **Menu** ou **X** no gamepad. Também é possível manter a confirmação pressionada no controle remoto. Escolha **Editar jogo** para alterar nome, ano, desenvolvedora, gênero e sinopse. Em **Alterar capa → Pesquisar capas**, consulte ROM hacks, Libretro ou Wikipedia e selecione uma miniatura. Também é possível usar uma imagem local ou um endereço HTTPS.

Os catálogos públicos não exigem chave de API. A busca Libretro usa o catálogo do console selecionado e guarda seu índice em cache. A busca de hacks consulta Romhack Plaza e, para Metroid, imagens editoriais do Omega Metroid. Sugestões de jogo-base são identificadas. Em **Buscar sinopses**, compare resultados de cinco idiomas e descrições de hacks, consulte a fonte e escolha o texto desejado.

As alterações são associadas à ROM pelo SHA-256. A busca automática preserva os campos editados. Use **Restaurar dados automáticos** para apagar as personalizações e recuperar os dados da busca. As personalizações e capas locais são incluídas no backup.

## Biblioteca de jogos

A tela principal apresenta o jogo em foco em uma área de destaque e organiza os títulos em prateleiras horizontais.

- **Continuar:** jogos abertos recentemente que ainda possuem um arquivo de ROM disponível.
- **NES:** ROMs identificadas como jogos de NES.
- **Game Boy Advance:** ROMs de GBA.
- **Super Nintendo:** ROMs de SNES.
- **Favoritos:** jogos marcados pelo usuário.

A seleção usa foco de controle remoto ou gamepad. O destaque visual acompanha o item selecionado, e a arte de capa pode ser apresentada junto ao título e às informações disponíveis.

A lista é formada por ROMs encontradas nas pastas compatíveis e por arquivos importados para o armazenamento privado do aplicativo. O Arcadia 8 não oferece um catálogo online de jogos.

## Importação e gerenciamento de ROMs

Abra **Explorar ROMs** na biblioteca para acessar o explorador integrado.

O explorador permite:

- Navegar pelas pastas acessíveis do armazenamento compartilhado.
- Abrir a pasta **Downloads**.
- Selecionar um ou vários arquivos.
- Selecionar todos os arquivos compatíveis da pasta atual ou limpar a seleção.
- Importar ROMs individuais ou arquivos ZIP.
- Atualizar a listagem, voltar uma pasta, retornar ao início ou fechar o explorador.

### Pastas reconhecidas automaticamente

O aplicativo procura ROMs nestes caminhos do armazenamento compartilhado:

| Sistema | Pasta |
| --- | --- |
| NES | `/sdcard/Roms/NES/` |
| GBA | `/sdcard/Roms/GBA/` |
| SNES | `/sdcard/Roms/SNES/` |

Também são identificados os jogos importados pelo próprio explorador, que ficam no armazenamento privado do aplicativo.

### Importação de arquivos ZIP

O explorador extrai somente arquivos com extensões compatíveis com os sistemas suportados. O nome do arquivo é reduzido ao nome-base durante a extração, sem preservar caminhos internos do ZIP.

Há limites para evitar importações excessivas:

- Até **100 entradas** por arquivo ZIP.
- Até **64 MiB** por ROM.
- Até **128 MiB** de dados extraídos por arquivo ZIP.
- ROMs com tamanho inferior ou igual a 16 bytes são rejeitadas.

### Detecção de duplicatas

Durante a importação, o aplicativo compara o sistema, o tamanho e o hash SHA-256 dos arquivos. ROMs já importadas são ignoradas e contabilizadas como duplicadas no resultado da operação.

Antes de concluir a importação de uma ROM individual, o aplicativo verifica se o arquivo de origem manteve tamanho e data de modificação estáveis e compara o SHA-256 da cópia temporária com o original. Uma cópia incompleta ou alterada é descartada. As ROMs importadas são copiadas para a pasta privada do aplicativo. A remoção do aplicativo apaga esses arquivos e os demais dados privados, salvo se houver uma cópia externa.

## Capas e informações dos jogos

O Arcadia 8 possui um serviço de busca de metadados implementado em `MetadataScraper.kt`.

### Como funciona

1. O nome do arquivo da ROM é normalizado para gerar um título de pesquisa.
2. O aplicativo consulta primeiro a Wikipedia em português.
3. Quando não encontra uma correspondência suficientemente forte, tenta a Wikipedia em inglês.
4. Resultados com baixa confiança são descartados para reduzir o risco de associar a capa ou a descrição de outro jogo.
5. Os dados aceitos são armazenados em cache para uso posterior.

A busca é iniciada durante a atualização da biblioteca. A opção **Configurações → Buscar capas e dados** solicita uma nova verificação manual e mostra o progresso.

O serviço atual pode preencher o título, a descrição e o endereço da capa. Ele não garante que autor, ano, gênero ou número de jogadores sejam encontrados. Esses campos podem permanecer vazios.

### Cache e conexão

- As consultas usam a API da Wikipedia.
- As capas são baixadas somente por HTTPS.
- O download de cada imagem tem limite de 4 MiB.
- As imagens são armazenadas em cache no dispositivo e decodificadas em tamanho adequado à interface.
- Uma tentativa automática malsucedida não é repetida antes de seis horas, salvo quando o usuário solicita uma nova busca manual.

A conexão com a internet é necessária para consultar metadados e baixar capas. A biblioteca local e os jogos já importados não dependem de um catálogo online.

## Controles

O aplicativo foi projetado para funcionar com controles de TV e gamepads. Os mapeamentos padrão podem variar conforme o dispositivo; os perfis permitem ajustar os comandos reconhecidos pelo Android.

### Navegação na biblioteca

| Ação | Controle Xbox (padrão) | Controle remoto da TV |
| --- | --- | --- |
| Navegar | Direcional ou analógico esquerdo | Direcional |
| Abrir jogo selecionado | A | OK |
| Adicionar ou remover favorito | Y; também Menu ou toque longo em OK | Menu ou toque longo em OK |

### Mapeamentos padrão durante o jogo

Os mapeamentos abaixo representam o padrão de um controle Xbox. A coluna do console indica o botão lógico enviado ao núcleo de emulação.

| Entrada do Xbox | NES | GBA | SNES |
| --- | --- | --- | --- |
| A | B | B | B |
| B | A | A | A |
| X | B | Não atribuído | Y |
| Y | A | Não atribuído | X |
| LB / L1 | Não atribuído | L | L |
| RB / R1 | Não atribuído | R | R |
| Start | Start | Start | Start |
| Select | Select | Select | Select |
| Direcional / analógico esquerdo | Direções | Direções | Direções |

O botão **OK** do controle remoto é reconhecido como ação principal. A disponibilidade de cada botão lógico depende do sistema e do jogo.

### Menu durante o jogo

O menu do emulador pode ser aberto pelo botão **Voltar** do controle remoto ou pelo botão **Guide/Mode** do gamepad. A combinação **Select + Start** também abre o menu.

O menu disponibiliza:

- Continuar o jogo.
- Selecionar um dos três espaços de salvamento.
- Salvar ou carregar o estado selecionado.
- Reiniciar o jogo.
- Alterar a proporção de imagem, quando disponível.
- Alternar entre filtro nítido e suave.
- Voltar à biblioteca.

### Configuração dos controles

Abra **Configurações → Controles** para configurar os perfis.

1. Escolha NES, GBA ou SNES.
2. Selecione a ação que deseja configurar.
3. Pressione o botão físico ou a direção que deverá executar aquela ação.
4. O mapeamento é salvo no perfil do console selecionado.

Os perfis são independentes. Alterar o controle de um console não modifica os outros. A opção **Restaurar padrões** recupera o mapeamento original do sistema selecionado.

A tela de configuração reconhece botões físicos e direções de direcional ou analógico. Os botões **Voltar** e **Mode** são reservados para abrir ou fechar o menu durante a partida e não podem ser atribuídos a ações do jogo. As ações apresentadas variam de acordo com o console: NES possui A e B; GBA acrescenta L e R; SNES possui A, B, X, Y, L e R. Start, Select e as quatro direções também podem ser configurados.

### Mais de um controle

O reprodutor mantém até quatro portas de entrada e associa gamepads à próxima porta disponível conforme são utilizados. Gamepads adicionais, além das quatro portas, são ignorados para evitar que compartilhem comandos. Quando um controle é desconectado, sua porta fica livre para um novo dispositivo; os controles que continuam conectados mantêm suas portas, evitando deslocar entradas ainda pressionadas. Controles remotos e dispositivos que não sejam reconhecidos como joystick são direcionados à primeira porta. Ao retornar ao jogo depois de ele ficar em segundo plano, o aplicativo verifica dispositivos removidos enquanto os avisos de desconexão estavam suspensos e libera as portas correspondentes.

O funcionamento de vários controles ao mesmo tempo depende do núcleo Libretro, do jogo e do hardware conectado. A compatibilidade de todos os modelos de controle ainda não foi validada.

## Emulação, imagem e salvamentos

### Núcleos de emulação

| Sistema | Núcleo utilizado |
| --- | --- |
| NES | FCEUmm |
| GBA | mGBA |
| SNES | Snes9x |

O emulador é executado em um processo Android separado, identificado como `:player`. Isso permite encerrar o processo do jogo ao sair do reprodutor e liberar os recursos nativos utilizados por ele.

### Opções de imagem

- **NES:** proporção 4:3 ou modo de pixels perfeitos.
- **GBA e SNES:** proporção padrão definida pelo núcleo.
- **Filtro:** alternância entre imagem nítida e suave.

A opção de proporção do menu é exibida somente durante jogos de NES.

### Salvamentos

Cada jogo possui três espaços independentes para estados de jogo, além do estado automático.

| Tipo | Finalidade |
| --- | --- |
| Estado automático | Permite retomar o jogo após sair ou interromper a execução. |
| Slots 1, 2 e 3 | Salvamentos manuais independentes, selecionados no menu do emulador. |
| SRAM | Dados persistentes de bateria utilizados pelos jogos e pelo núcleo. |

O estado automático é salvo quando o aplicativo é pausado ou quando o usuário retorna à biblioteca. Na próxima abertura do jogo, o aplicativo tenta restaurar esse estado.

Os salvamentos são identificados por jogo e gravados com `AtomicFile`, que mantém um backup durante a substituição. A leitura usa o mecanismo de recuperação do `AtomicFile`, reconhece backups pendentes e aplica limites de tamanho para evitar carregar arquivos inesperadamente grandes. Isso reduz o risco de perder um salvamento após uma interrupção durante a gravação.

### Backup e identificação dos saves

Na biblioteca, abra **Configurações → Backup de saves** para exportar ou restaurar um arquivo ZIP pelo seletor de documentos do Android. O backup inclui saves de bateria, estados automáticos, slots manuais e suas miniaturas disponíveis. ROMs e dados da conta RetroAchievements ficam de fora. Guarde as ROMs separadamente.

A restauração substitui os saves correspondentes após confirmação. Os demais saves permanecem no aparelho. Use uma cópia de segurança antes de reinstalar o aplicativo ou trocar de dispositivo.

Os slots exibem a data do save e, quando a captura está disponível, uma miniatura da partida. Ao salvar em um slot ocupado, o aplicativo solicita confirmação.

## Armazenamento de dados

Os arquivos importados e os dados de emulação ficam no armazenamento privado do aplicativo. Os caminhos abaixo são subpastas do diretório interno de dados ou do diretório de cache do Android:

| Dados | Diretório relativo |
| --- | --- |
| ROMs importadas | `files/imported-roms/` |
| Dados de bateria (SRAM) | `files/saves/` |
| Estados automáticos e slots | `files/states/` |
| Dados auxiliares dos núcleos | `files/system/` |
| Capas em cache | `cache/covers/` |

Os caminhos internos completos são definidos pelo Android e variam conforme o dispositivo e o usuário instalado.

A biblioteca também pode localizar ROMs nas pastas compartilhadas `/sdcard/Roms/` indicadas anteriormente. O acesso a essas pastas depende da permissão de armazenamento e das regras de armazenamento da versão do Android utilizada.

## Compatibilidade e limitações

### Requisitos do aplicativo

- Android 8.0 (API 26) ou superior.
- OpenGL ES 2.0.
- Arquitetura ARM de 32 ou 64 bits: `armeabi-v7a` ou `arm64-v8a`.
- Controle remoto ou gamepad para navegação e comandos durante o jogo.

O aplicativo declara suporte opcional aos recursos Android TV, tela sensível ao toque e gamepad. OpenGL ES 2.0 é o requisito gráfico declarado no manifesto.

### Limitações conhecidas

- Não existe catálogo online de jogos.
- O aplicativo não fornece ROMs comerciais nem links para baixá-las.
- Capas e metadados dependem da disponibilidade e da qualidade dos resultados da Wikipedia.
- Autor, ano, gênero e número de jogadores não são preenchidos de forma garantida pelo serviço atual de metadados.
- O limite de leitura e importação de ROMs é de 64 MiB por arquivo.
- A navegação direta por pastas compartilhadas utiliza o modelo de armazenamento legado do Android; o comportamento pode variar entre fabricantes e versões do sistema.
- O evento de desbloqueio real e a notificação OSD de uma conquista ainda precisam de validação ponta a ponta.
- O número efetivo de jogadores simultâneos depende do jogo, do núcleo e dos controles conectados.

## Arquitetura do projeto

O aplicativo é organizado em componentes Kotlin, layouts e recursos Android.

| Arquivo | Responsabilidade |
| --- | --- |
| `LibraryActivity.kt` | Tela principal, prateleiras, foco, favoritos e atualização da biblioteca. |
| `Library.kt` | Localização, leitura e identificação das ROMs. |
| `TileAdapter.kt` | Itens de jogo e interação com os cartões da biblioteca. |
| `PlayerActivity.kt` | Inicialização do núcleo, entrada dos controles, menu e salvamentos. |
| `RomExplorerActivity.kt` | Navegação, seleção, importação de ROMs e extração de ZIP. |
| `ControllerSettingsActivity.kt` | Interface de configuração dos controles. |
| `ControllerProfiles.kt` | Mapeamentos padrão e personalizados por console. |
| `ConsoleSystem.kt` | Sistemas, extensões e nomes das bibliotecas nativas. |
| `MetadataScraper.kt` | Pesquisa e cache de metadados na Wikipedia. |
| `Covers.kt` | Download, decodificação e cache de capas. |
| `Paths.kt` | Diretórios de ROMs, capas, SRAM e estados de jogo. |
| `Prefs.kt` | Favoritos, jogos recentes e preferências da biblioteca. |
| `RetroAchievementsActivity.kt` | Login, estado da conta e gerenciamento da sessão RetroAchievements. |
| `RetroAchievementsStore.kt` | Persistência criptografada do token de sessão via Android Keystore. |
| `Game.kt` | Modelo de dados dos jogos. |
| `GlassView.kt` e `CoverDrawable.kt` | Elementos visuais da seleção e capas geradas. |

### Principais tecnologias

- Kotlin e Android SDK.
- Android Gradle Plugin 8.5.2.
- Kotlin Android Plugin 2.0.21.
- Gradle 8.9.
- LibretroDroid 0.14.0.
- FCEUmm, mGBA e Snes9x.
- AndroidX Activity, Lifecycle e RecyclerView.
- Kotlin Coroutines.
- `rcheevos` v12.5.0 e LibretroDroid 0.14.0 integrado localmente.
- OpenGL ES 2.0.

As versões e dependências acima correspondem à configuração atual dos arquivos Gradle do repositório e podem mudar em atualizações futuras.

## Compilação

### Requisitos de desenvolvimento

- JDK 17.
- Android SDK com plataforma 34.
- Android SDK Build Tools 34.
- Bash, `curl`, `unzip` e `sha256sum` para preparar os núcleos.
- Acesso à internet para baixar Gradle, dependências e bibliotecas nativas.

No Windows, utilize WSL ou um ambiente Bash compatível. O repositório contém o wrapper `gradlew` para shell; não contém atualmente o arquivo `gradlew.bat`.

### 1. Obter os núcleos nativos

Na raiz do repositório, execute:

```sh
cd app
bash cores/fetch-cores.sh
```

O script baixa FCEUmm, mGBA e Snes9x para `armeabi-v7a` e `arm64-v8a`, extrai as bibliotecas para `src/main/jniLibs/` e gera `cores/SHA256SUMS`.

Os binários são obtidos do [Libretro Buildbot](https://buildbot.libretro.com/). O endereço utilizado aponta para a versão nightly mais recente; portanto, os binários podem mudar entre compilações. O arquivo `SHA256SUMS` registra os hashes dos arquivos baixados naquela execução, mas não representa uma assinatura digital do fornecedor.

### 2. Compilar a versão de depuração

Ainda dentro da pasta `app`:

```sh
./gradlew assembleDebug
```

O Gradle executa a tarefa `checkCores` antes da compilação. Ela interrompe o processo e informa o arquivo ausente caso algum dos seis núcleos nativos não esteja presente.

O APK de depuração será gerado em:

```text
app/build/outputs/apk/debug/app-debug.apk
```

### 3. Instalar em um dispositivo conectado

Com a depuração USB ou ADB sem fio habilitada:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

A opção `-r` reinstala o aplicativo preservando os dados quando a assinatura do APK é compatível com a versão já instalada.

### 4. Compilar uma versão de lançamento

A compilação de lançamento exige uma chave privada de assinatura própria. Essa chave e a senha não fazem parte do repositório.

Crie `app/keystore.properties` localmente, sem adicioná-lo ao Git:

```properties
storeFile=/caminho/fora/do/repositorio/arcadia8-release.jks
storePasswordFile=/caminho/fora/do/repositorio/arcadia8-release.password
keyAlias=alias-da-chave
```

O arquivo indicado por `storePasswordFile` deve conter a senha do keystore. A configuração atual usa essa mesma senha como senha da chave.

Como alternativa, configure as variáveis de ambiente:

- `RETRO_RELEASE_STORE_FILE`
- `RETRO_RELEASE_STORE_PASSWORD_FILE`
- `RETRO_RELEASE_KEY_ALIAS`

Depois, execute:

```sh
./gradlew assembleRelease
```

A tarefa de verificação de assinatura interrompe a compilação quando a chave não está configurada corretamente. A chave, o arquivo de senha e suas cópias de segurança devem permanecer fora do repositório.

O APK de lançamento será gerado em:

```text
app/build/outputs/apk/release/app-release.apk
```

## Assinatura e verificação do APK

Antes de distribuir um APK, calcule seu SHA-256 e confira o certificado de assinatura:

```sh
sha256sum app-release.apk
apksigner verify --verbose --print-certs app-release.apk
```

O `apksigner` faz parte do Android SDK Build Tools. Registre o hash do APK e o digest SHA-256 do certificado nas notas da versão distribuída. Para confirmar a autenticidade de um arquivo recebido, compare esses valores com informações obtidas de uma fonte confiável do projeto.

Os APKs de depuração utilizam a chave de depuração do usuário da máquina de compilação, localizada normalmente em `~/.android/debug.keystore`. Essa assinatura é diferente da chave privada configurada para lançamentos. O Android não permite instalar uma atualização sobre outra versão quando as assinaturas são incompatíveis; pode ser necessário desinstalar a versão anterior, o que remove os dados privados do aplicativo.

## Testes registrados

A validação foi realizada no Samsung Galaxy A01 (Android 12) e na Android TV **TCL 43S615** (Android 11, ARM de 32 bits), usando ADB USB ou sem fio.

Foram verificadas:

- Instalação, abertura e navegação da biblioteca, incluindo os ajustes de espaçamento, prateleiras e área de destaque.
- Inicialização de jogos NES, GBA e SNES em hardware de teste.
- RetroAchievements: login, persistência da sessão, identificação de ROMs e carregamento de conjuntos; no A01 foram carregadas 44 conquistas de Metroid Fusion e 174 de Super Mario World.
- Lista de conquistas e progresso aberta na TCL 43S615.
- Menu do jogador, tela de conquistas, explorador de ROMs e perfis de controles.
- Salvamentos e retomada/reconexão verificados; controles Bluetooth e USB confirmados pelo usuário.

A validação do aviso OSD após um desbloqueio legítimo ainda está pendente. Os testes registrados não representam garantia de compatibilidade com todos os modelos de gamepad, televisores ou jogos.

Esses registros descrevem os testes realizados no dispositivo indicado; não representam garantia de compatibilidade com todos os televisores, controles ou ROMs.

## Projeto original, créditos e licenças

### Projeto original e atribuição

O Arcadia 8 é derivado do **Retro**, aplicativo de jogos retrô para Android TV criado por **Udhaykumar Bala**.

- Projeto original: [udhaykumarbala/tv-vibehack-retro](https://github.com/udhaykumarbala/tv-vibehack-retro)
- Autor original: [Udhaykumar Bala](https://github.com/udhaykumarbala)
- Licença do projeto original: GNU General Public License v3.0.

O Arcadia 8 é um projeto derivado independente. Não é o repositório oficial do Retro, e as alterações específicas do Arcadia 8 são de responsabilidade deste projeto.

### Créditos de componentes e recursos

- [LibretroDroid](https://github.com/Swordfish90/LibretroDroid), de Filippo Scognamiglio, frontend Libretro para Android.
- [FCEUmm](https://github.com/libretro/libretro-fceumm), núcleo utilizado para NES.
- [mGBA](https://github.com/libretro/mgba), núcleo utilizado para Game Boy Advance.
- [Snes9x](https://github.com/libretro/snes9x), núcleo utilizado para Super Nintendo.
- [Libretro Buildbot](https://buildbot.libretro.com/), origem dos binários Android dos núcleos.
- [Outfit](https://github.com/Outfitio/Outfit-Fonts), tipografia licenciada sob SIL Open Font License 1.1. Consulte `app/FONT-LICENSE-OFL.txt`.
- [tv-vibehack](https://github.com/Gathin23/tv-vibehack), de Gathin23, referência visual e de destaque em vidro, sob licença MIT.

Consulte as licenças de cada componente e núcleo em seus respectivos repositórios. Os créditos acima não substituem os avisos de licença distribuídos com cada dependência.

### Política de ROMs

- Este repositório não distribui ROMs comerciais.
- O usuário deve importar seus próprios arquivos de jogos, obtidos legalmente.
- Não envie ROMs, dumps de cartuchos ou arquivos de jogos ao Git.
- Arquivos de ROM e materiais locais de teste são excluídos pelo `.gitignore`.
- O aplicativo não oferece catálogo online nem serviço de download de jogos.

## Aviso sobre direitos autorais e pirataria

O **Arcadia 8 não apoia, incentiva, aprova ou promove a pirataria**.

O aplicativo destina-se à execução de cópias de jogos que o próprio usuário possui legalmente. Utilize somente ROMs obtidas de seus próprios jogos adquiridos legalmente, por meio de cópias realizadas a partir das mídias originais, quando permitido pela legislação aplicável.

O projeto não fornece, hospeda, distribui ou disponibiliza ROMs comerciais, jogos protegidos por direitos autorais ou links para seu download.

**A responsabilidade pela origem, legalidade e utilização das ROMs importadas é inteiramente do usuário.** A possibilidade de realizar uma cópia privada depende da legislação aplicável em cada localidade.

O Arcadia 8 é um projeto independente de emulação, desenvolvido para fins de preservação, compatibilidade e execução de jogos legalmente obtidos.

### Licença do Arcadia 8

O código derivado do Arcadia 8 permanece sob a **GNU General Public License v3.0 (GPL-3.0)**. Consulte o arquivo [LICENSE](LICENSE) para obter o texto completo da licença.
