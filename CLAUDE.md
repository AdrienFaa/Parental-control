# CLAUDE.md

Guide pour les agents (et humains) qui travaillent sur ce dépôt. À lire avant toute modification.

## Le projet

Application Android de contrôle parental, positionnée « européenne et respectueuse de la vie privée » (RGPD).
Promesse : **alerter le parent immédiatement en cas de problème grave** vécu par l'enfant, sans exploiter
les données de l'enfant.

- Porteur du projet : Adrien. Langue de travail : **français** (échanges, commentaires, textes d'interface).
  Les identifiants de code restent en anglais.
- **Nom affiché : « MisterCharles »** (choix d'Adrien du 10/12/2026, après Lumi, Charlie, Charles et MrCharles). Il n'est écrit
  qu'à deux endroits : `Brand.NAME` (`core/presentation`) et les `app_name` des deux applis. Le package technique
  reste neutre (`eu.parentalcontrol`). Ne pas inventer d'autre nom. Ne jamais utiliser « WAF ».

## Périmètre du MVP

Dans le MVP :

- **Alertes graves uniquement**, par gravité : suicide ou automutilation (gravité maximale),
  harcèlement (victime ou auteur), contenu sexuel et grooming, violence et menaces, drogues (`DRUGS`), alcool (`ALCOHOL`, séparé des drogues par Adrien le 11/12/2026,
  nom réseau de `DRUGS` gardé à `DRUGS_ALCOHOL` pour la compatibilité, voir `AlertCategory.wireName`),
  haine et racisme (`HATE_RACISM`, ajouté par Adrien le 10/12/2026 ; radicalisation exclue à sa demande),
  navigateur non surveillé installé (`UNMONITORED_BROWSER`, voir plus bas).
- **Sources** : WhatsApp, Instagram, Snapchat, TikTok via l'`AccessibilityService`.
  **Navigateurs** (décision d'Adrien du 10/12/2026, une entrée `SourceApp` par navigateur) : Chrome, Samsung Internet,
  Firefox, Edge, Opera, Brave. **YouTube** : seul le champ de recherche, validé, est lu (`CaptureMode.SEARCH_BOX`).
  Le parent désactive chaque appli, enfant par enfant ; les navigateurs sont regroupés sur une seule ligne « Navigateurs »
  (`SettingsTexts.appToggles`, Adrien 13/12/2026) qui les coupe tous ensemble ; une appli désactivée n'est pas analysée. Seule la barre d'adresse est lue (`BrowserAddressBar`), une fois la saisie validée (barre sans focus),
  navigation privée comprise ; jamais le contenu des pages. **Pas de filtre ni de blocage** (ni VPN ni DNS).
  `WebSearchExtractor` tire la recherche et le site de l'adresse ; `WebSearchClassifier` repère la pornographie
  (termes FR/EN + sites, toujours signalée) et passe la recherche au détecteur des messages pour le reste.
  Le message déclencheur gardé est « Recherche : … » ou « Site : … », jamais l'adresse complète.
  **Navigateur non surveillé** : `InstalledBrowsersWatcher` liste les applis qui ouvrent des liens http/https
  (`<queries>` dans le manifeste, **jamais QUERY_ALL_PACKAGES**) au démarrage et à chaque ACTION_PACKAGE_ADDED ;
  chaque navigateur inconnu est signalé une fois (`UnmonitoredBrowsers`, `Alert.appName`).
  Clavier personnalisé prévu plus tard en complément.
- **Appli Enfant** : installation, consentement, explication claire de ce qui est analysé.
- **Appli Parent** : profil de l'enfant, liste des alertes (type, gravité, appli, heure),
  notification immédiate, bouton « Voir le message ».

Hors MVP (ne pas développer sans décision d'Adrien) : **SMS** (retirés le 10/12/2026 : Google Play
refuse les permissions SMS pour le contrôle parental), planning et limites de temps d'écran,
détection d'images, localisation, filtrage ou blocage de sites, autres catégories (dépression, body shaming…),
Discord/Messenger/LINE, iOS et web, volet école, abonnement payant.

## Règles de vie privée (non négociables)

1. **L'analyse se fait sur le téléphone de l'enfant.** Aucun texte n'est envoyé à un serveur pour être analysé.
2. **Aucun texte brut n'est conservé**, sauf le message qui a déclenché une alerte.
3. Ce message déclencheur est **chiffré au repos** sur le téléphone de l'enfant, **transmis chiffré de bout
   en bout** seulement si le parent le demande, et **supprimé après 30 jours** (`PrivacyPolicy.EVIDENCE_RETENTION`).
4. Par défaut, une alerte ne contient que **catégorie, gravité, appli, heure** (voir `Alert`).
5. **Ne jamais journaliser** (Logcat, crash reports, analytics) le contenu d'un message.
   `CapturedText` n'est pas une data class exprès : son `toString()` masque le texte. Garder ce comportement.
6. L'enfant est informé de l'existence de l'app et de ce qu'elle voit (écran de consentement).
7. Ne pas élargir la liste des applis lues par l'accessibilité (`accessibility_service_config.xml`, identique
   aux `packageNames` de `SourceApp`) sans décision produit : c'est aussi une exigence Play Store.

Toute modification qui touche à ces règles doit être signalée explicitement à Adrien.

## Architecture

Un seul projet Gradle, **deux applis** (choix d'Adrien du 10/12/2026) :

```
app-child/        Appli Enfant : écrans (ui/), ChildRepository + démo (data/), câblage capture -> analyse -> alerte (ChildApp)
app-parent/       Appli Parent : tous les écrans des maquettes (ui/), ParentRepository + démo (data/), notifications
core/model/       Kotlin pur. Alert, AlertCategory, Severity, SourceApp, CapturedText, PrivacyPolicy
core/crypto/      Kotlin pur. EvidenceVault, DeviceKeys + TinkEndToEndCipher (HPKE + Ed25519), PairingFingerprint
core/sync/        Kotlin pur. Protocole du relais (api/), HttpRelayApi, ParentLink, ChildLink, FamilyMessage,
                  StoredEvidenceVault
core/sync-android/ Bibliothèque Android. KeystoreSecureStorage (chiffré par l'Android Keystore), RelaySettings, SyncLoop
core/presentation/ Kotlin pur. Textes et règles d'affichage partagés : libellés des alertes, numéros d'aide,
                  message pré-écrit du chat, contenu de la notification, politique de notification, boîte d'alertes
core/ui/          Bibliothèque Android. Charte Compose : couleurs, polices Plus Jakarta Sans + Inter (OFL, embarquées),
                  composants épurés (boutons, lignes fines, interrupteurs, pastilles, onglets)
child/capture/    Bibliothèque Android. MessagingAccessibilityService, CaptureSink
child/detection/  Kotlin pur. TextClassifier, DetectionPipeline, AnchorClassifier (IA), KeywordClassifier
                  (repli), LazyTextClassifier, BpeTokenizer, OnnxScoringModel, ModelTextClassifier (futur)
server/           Kotlin/Ktor. Relais aveugle local (SQLite), voir server/README.md
ml/               Python. Export du détecteur IA, phrases de référence, jeu d'évaluation (voir ml/README.md)
```

Flux côté enfant : `MessagingAccessibilityService` → `CaptureSink` (implémenté par
`ChildApp`) → `DetectionPipeline` → si gravité ≥ seuil : `Alert` + message déclencheur dans `EvidenceVault`
→ `ChildLink.publishAlert` : chiffré pour chaque téléphone parent → relais → `ParentLink.sync` côté parent.

### Relais et appairage

- Relais aveugle (`server/`) : il ne voit que des identifiants aléatoires, des clés publiques et des paquets
  chiffrés, effacés à la lecture ou après 30 jours. En local : `./gradlew :server:run`, l'émulateur le joint par
  `http://10.0.2.2:8080`. Serveur de test chez Scaleway Paris (choix d'Adrien du 10/12/2026, STARDUST1-S,
  résiliable) : workflow « Serveur Scaleway » (`deployer` / `supprimer`), voir `docs/serveur-scaleway.md`.
- Seul le parent a un compte (e-mail + code à 6 chiffres, affiché dans la console du serveur en local).
  L'enfant n'a pas de compte : appairage par code à 6 chiffres ou QR (`PairingCode`), puis nombre de
  vérification identique sur les deux écrans (`PairingFingerprint`), confirmé par le parent.
- Chaque paquet est chiffré HPKE pour un appareil et signé Ed25519 par l'expéditeur, lié au couple
  expéditeur/destinataire (`MessageContext`) et complété à une taille fixe pour ne pas trahir la catégorie.
- Chat MVP sans champ libre : `ChatRequest(promptId)` du parent, `ChatReply(replyIndex)` de l'enfant.
- `core/crypto` et `core/sync` ne dépendent de Tink qu'en `compileOnly` ; Android reçoit `tink-android`
  via `core/sync-android`.
- Écrans branchés : `RelayParentRepository` (app-parent) et `RelayChildRepository` (app-child) remplacent les
  dépôts de démo. L'adresse du relais est fixée à la fabrication (`-PrelayUrl=…`, défaut `http://10.0.2.2:8080`).
- Compte de test sur le serveur Scaleway : `test@mistercharles.test`, code fixe `123456` (`RELAY_DEMO_LOGIN`, aucun e-mail).
  Servira aussi de compte de démonstration pour la revue Google Play. Jamais en production.
- Test chez des amis : workflow « APK de test » (adresse du serveur Scaleway trouvée automatiquement),
  `docs/test-entre-amis.md`. Codes de connexion par SMTP (Gmail, secrets `SMTP_*`), sinon dans la console.
- Notifications Google (FCM, décision d'Adrien du 10/12/2026) : le relais n'envoie à Google qu'un signal vide
  haute priorité (`FcmPushNotifier`, API HTTP v1, secret GitHub `FCM_SERVICE_ACCOUNT_JSON`) ; l'appli relève ses
  paquets chiffrés puis affiche elle-même la notification. **Seul `firebase-messaging`** : ni Analytics, ni
  Crashlytics, ni Auth. Firebase est initialisé à la main (`PushSupport`) depuis `firebase/google-services.json`
  (commité, identifiants publics). `WakeGate` : en arrière-plan avec FCM, la synchro dort jusqu'au signal (15 min
  au plus) ; au premier plan ou sans FCM, repli sur l'attente en direct (« long polling »).
- Pas encore : second téléphone parent, déploiement UE.

Principes :

- La logique métier va dans des **modules Kotlin purs** (`core/*`, `child/detection`), testables sans Android.
  Les modules Android restent minces.
- `app-parent` ne dépend jamais de `child/*` : l'appli Parent ne doit pas embarquer le code de capture
  ni demander les permission d'accessibilité.
- **Batterie** (appli Enfant) : ne lire l'écran que pour une appli suivie et activée, écran allumé, une fois les
  événements calmés (`CaptureThrottle`) ; ne jamais réanalyser un texte vu (`RecentTextFilter`) ; en arrière-plan, la synchro
  dort jusqu'au signal FCM (PR 10). Compteurs `ActivityStats` (nombres seulement) dans l'écran debug
  « Tester l'IA ». Mesure : une capture de l'écran Batterie demandée aux testeurs, `docs/test-batterie.md`.
- **Plus de niveau affiché, seulement des « alertes »** (Adrien, 13/12/2026) : ni « Grave » ni « À surveiller » à
  l'écran ; en interne, toute alerte part en `CRITICAL`. Seuil de
  détection par sujet (`Severity.detectionThreshold`) : mal-être, drogues et alcool dès HIGH, comme avant
  « Grave » + « À surveiller » ; harcèlement, sexuel, violence, haine CRITICAL seulement ; la pornographie
  dans les navigateurs et le navigateur non surveillé restent signalés. Plus de réglage
  « Sensibilité », ni de résumé de 20 h, ni de « Pas de bruit la nuit » : toute alerte est immédiate.
- Aucun réglage n'est présenté comme « recommandé » (Adrien, 11/12/2026) : tout est coché par défaut, le parent décide.
- Aucune gravité visible par le parent (ni pastille, ni « Grave » dans la notification). `LOW`, `MEDIUM` et `HIGH` restent internes
  au détecteur ; une alerte HIGH venue d'une ancienne appli Enfant est ignorée côté Parent.

### Écrans et charte (validés par Adrien le 10/12/2026)

- Maquettes : artifact « Maquettes parcours parent et enfant » (numéros P01…P17, C01…C13 repris en commentaire).
- Très épuré, pas d'aplats de couleur, lignes fines. Gris + turquoise `#11E5D5` (jamais pour du texte),
  encre `#0B2A2A` pour les textes et le bouton principal. **Orange `#FEC000` réservé aux problèmes**
  (points des alertes, protection coupée). Couleurs dans `AppColors`.
- Les écrans ne parlent qu'à `ParentRepository` / `ChildRepository`. Les implémentations `Demo*` simulent le
  réseau ; le transport réel (`core/sync`) se branche derrière sans toucher aux écrans.
- Installation Enfant (Adrien, 13/12/2026, retour d'un testeur) : explication › accord › **toutes les autorisations sur
  un seul écran** (notifications puis Accessibilité, retour automatique dans l'appli) › code des parents › vérification.
  Plus aucune demande après l'association (`baseScreen`). L'accord reste avant l'Accessibilité (Google Play).
  Avant l'association, le service ne lit rien (`CaptureSink.isWanted`).
- Chat : demande pré-écrite (`ChatTexts`), deux réponses seulement (`ChildReply`), pas de champ libre.
- Notification parent : courte = nombre + points par enfant, sans nature (écran verrouillé, `publicVersion`) ;
  développée = nature de chaque alerte. Les alertes graves sont toujours immédiates (`NotificationPolicy`).
- Le message déclencheur affiché au parent n'est jamais gardé dans l'état : il vit le temps de l'affichage.
- **Paquets d'alertes** (Adrien, 13/12/2026) : les alertes d'un même enfant sur un même sujet dans les 30 min qui
  suivent la première forment un paquet (`AlertBundles`) : une seule ligne, une seule sonnerie, puis mise à jour
  sans bruit. Ouvert (P08b), chaque message se lit un par un. Côté enfant, `RepeatedFindingFilter` ignore le même
  texte sur le même sujet pendant 30 min (empreintes seulement, jamais le texte).
- Genre de l'enfant inconnu : formulations neutres (« MisterCharles a identifié… », « en parler ensemble »).
- Captures : `SCREENSHOTS_DIR=/tmp/captures ./gradlew :app-parent:testDebugUnitTest` (Robolectric, sans émulateur).
- **V2 (appli Parent seulement, 11/12/2026)** : mêmes écrans, animations ajoutées (`app-parent/.../ui/motion/`).
  Effet signature : gouttes pleines turquoise qui pâlissent (`DropWave`). Règles, valeurs et interdits : `docs/mouvement.md`.
  Respecter « Supprimer les animations » (`LocalReducedMotion`). Faire valider chaque effet par Adrien en GIF (`MotionScreenshots`).

### Détection IA (sans données d'entraînement)

- `AnchorClassifier` : modèle d'embedding Horizon-Labs/multilingual-embedding-small (Apache-2.0, base
  mmBERT-small) en ONNX int8, comparé à des phrases de référence (`ml/anchors_fr.tsv`). Qualité et limites
  mesurées dans `ml/README.md` : environ 1 message à risque sur 2 détecté, drogues et suicide plus faibles.
- Les mots-clés explicites (`KeywordClassifier`) s'ajoutent toujours à l'IA (`CombinedClassifier`).
- `ChildApp` charge le détecteur au premier message (`LazyTextClassifier`) depuis `assets/ml/`
  (copié hors de l'APK par `ModelFiles`) et revient à `KeywordClassifier` si le modèle est absent.
- Le modèle (~118 Mo) n'est **jamais commité** : `python ml/export_embedding.py` puis `ml/install_model.sh`,
  ou l'APK produit par la CI « Prototype IA » (`ml-prototype.yml`). Sans lui, l'appli marche aux mots-clés.
- `BpeTokenizer` réimplémente en Kotlin pur le tokeniseur Hugging Face ; `ExportedModelGoldenTest`
  (si `ML_ARTIFACTS_DIR` est défini) et `ModelOnDeviceTest` (émulateur) vérifient l'égalité avec Python.
- `child/detection` ne dépend d'ONNX Runtime qu'en `compileOnly` ; l'appli Enfant fournit `onnxruntime-android`.
- APK Enfant avec le modèle : ~200 Mo, au-delà de la limite Play Store pour un APK de base. Avant publication :
  App Bundle avec le modèle en « asset pack » (Play Asset Delivery) et élagage du vocabulaire.
- Build debug : appli « Tester l'IA » (`src/debug`) pour essayer une phrase, mesurer la vitesse et
  « Simuler un message WhatsApp reçu » (vraie alerte, utile sur émulateur sans WhatsApp).
  Son icône est **cachée dans les APK des testeurs** (`-PaiTestApp=false`, workflow « APK de test », vérifié par
  `aapt2`) : un testeur avait ouvert cet écran au lieu de l'appli Enfant (12/12/2026).
- Améliorer la détection sans entraînement = enrichir `ml/anchors_fr.tsv`, puis vérifier sur
  `ml/eval/fr_messages_v0.tsv` (ne jamais y copier une phrase d'évaluation).

## Hypothèses en attente de validation

- Hébergement de production du relais (PostgreSQL, sauvegardes, nom de domaine) : plus tard.
- Pas de confidentialité persistante (forward secrecy) au MVP : rotation des clés à prévoir.
- Français seul au départ. Android 8 (API 26) minimum.
- Pas d'injection de dépendances pour l'instant (câblage manuel dans `ChildApp`).

## Stack et versions

Kotlin (intégré à AGP 9, pas de plugin `kotlin-android`), Jetpack Compose + Material 3, Gradle 9.6,
AGP 9.5, JDK 17, compileSdk 37.2, targetSdk 36. Versions centralisées dans `gradle/libs.versions.toml`.

## Commandes

```bash
./gradlew test                                  # tous les tests unitaires
./gradlew :child:detection:test                 # tests d'un module
./gradlew assembleDebug                         # APK debug des deux applis
./gradlew :server:run                           # relais local sur http://127.0.0.1:8080 (Windows : gradlew.bat)

# Détecteur IA (Python 3.12+, voir ml/README.md)
python ml/export_embedding.py --out build/ml     # modèle, ancres, golden, évaluation, mesures
ml/install_model.sh build/ml                     # copie dans l'appli Enfant
ML_ARTIFACTS_DIR=$PWD/build/ml ./gradlew :child:detection:test   # + tests de conformité
```

La CI GitHub Actions (`.github/workflows/ci.yml`) lance `test assembleDebug` sur chaque PR.

## Règles de travail pour les agents

- Travailler sur une branche, jamais directement sur `main`. Demander à Adrien avant de pousser ou d'ouvrir une PR.
- Écrire des tests pour toute logique dans les modules Kotlin purs.
- Textes d'interface en français, tutoiement côté enfant, vouvoiement neutre ou impersonnel côté parent.
- Risques à garder en tête : validation Play Store de l'accessibilité, faux positifs
  (ils détruisent la confiance), fragilité de la lecture d'écran des applis tierces, RGPD et mineurs
  (à faire valider par un juriste).
- Ne pas ajouter de SDK tiers d'analytics, de publicité ou de crash reporting qui pourrait voir du contenu.
