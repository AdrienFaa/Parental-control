# Relais local (MVP)

Le relais fait le lien entre le téléphone de l'enfant et celui du parent. Il est « aveugle » :
il ne transporte que des paquets **chiffrés de bout en bout** et ne sait ni le type d'alerte, ni le
contenu d'un message. Pour le MVP, il tourne **sur votre PC**, gratuitement : aucun hébergement à payer.

## Ce qu'il fait

- **Compte parent** : e-mail + code à 6 chiffres (pas de mot de passe). En local, le code ne part pas
  par e-mail : il **s'affiche dans la fenêtre du serveur**.
- **Appairage d'un enfant** (sans compte) : l'appli Parent affiche un code à 6 chiffres (et un QR code),
  l'enfant le saisit, puis les deux téléphones affichent un **nombre de vérification** de 12 chiffres.
  S'il est identique, le parent confirme. Plusieurs enfants par parent.
- **Boîte aux lettres chiffrée** : alertes, « Voir le message », demandes pré-écrites et réponses.
  Chaque paquet est effacé dès sa lecture, et au plus tard **après 30 jours**.
- **Suppression du compte** : efface tout ce que le serveur garde.

Ce que le serveur stocke : l'e-mail du parent, des identifiants aléatoires d'appareils, leurs clés
publiques et les paquets chiffrés en attente. Pas de prénom, pas de numéro, pas de texte lisible.

## Lancer le serveur sur Windows

Le plus simple, avec Android Studio (qui contient déjà Java) :

1. Ouvrir le projet dans Android Studio.
2. En haut, dans la liste des configurations (à côté du bouton ▶), choisir **« Serveur local »**,
   puis cliquer sur ▶.
   *Si elle n'apparaît pas* : panneau **Gradle** (à droite) → `parental-control` → `server` → `Tasks`
   → `application` → double-cliquer sur **`run`**.
3. Dans la console, attendre : `Relais démarré sur http://127.0.0.1:8080`.

En ligne de commande (PowerShell, à la racine du projet) : `.\gradlew.bat :server:run`

Pour vérifier qu'il tourne : ouvrir http://localhost:8080/health dans un navigateur, il répond `ok`.
Pour l'arrêter : bouton ■ dans Android Studio (ou Ctrl+C).

La base de données est un simple fichier : `server/data/relay.db`. Pour tout remettre à zéro,
arrêter le serveur et supprimer ce dossier.

## Depuis l'émulateur Android

Les applis de test (build debug) joignent le serveur à l'adresse **http://10.0.2.2:8080** :
pour l'émulateur, `10.0.2.2` désigne votre PC. Rien à régler.

Pour tester parent et enfant en même temps, lancer **deux émulateurs** (un avec l'appli Parent,
un avec l'appli Enfant) : ils parlent au même serveur.

## Depuis un vrai téléphone (même Wi-Fi que le PC)

1. Lancer le serveur en écoutant sur le réseau local : variable d'environnement `RELAY_HOST=0.0.0.0`
   (dans la configuration « Serveur local » : *Edit Configurations* → *Environment variables*).
2. Autoriser Java dans le pare-feu Windows quand il le demande (réseau privé uniquement).
3. Dans l'appli, l'adresse du serveur devient celle du PC, par exemple `http://192.168.1.20:8080`
   (commande `ipconfig` pour la trouver).

## Depuis les téléphones d'amis (n'importe où)

Voir [`docs/test-entre-amis.md`](../docs/test-entre-amis.md) : tunnel gratuit Tailscale Funnel (adresse HTTPS
fixe, aucun port à ouvrir sur la box), APK fabriqués par GitHub avec cette adresse, envoi des codes par e-mail.

## Réglages (variables d'environnement)

| Variable | Défaut | Rôle |
|---|---|---|
| `RELAY_HOST` | `127.0.0.1` | Adresse d'écoute. `0.0.0.0` pour un vrai téléphone en Wi-Fi. |
| `RELAY_PORT` | `8080` | Port. |
| `RELAY_DB` | `data/relay.db` | Fichier de la base SQLite. |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASSWORD`, `SMTP_FROM` | (vide) | Envoi des codes par e-mail (ex. Brevo). Sans `SMTP_HOST` : code affiché dans la console. |

## Plus tard : déploiement en Europe (non fait)

Prévu, pas encore nécessaire pour le MVP :

- Héberger l'image Docker (`server/Dockerfile`) chez un hébergeur français (Scaleway Paris prévu,
  OVHcloud en alternative), derrière HTTPS.
- Remplacer SQLite par PostgreSQL (le SQL est déjà standard).
- Brancher Firebase Cloud Messaging (signal de réveil sans contenu) à la place de `LoggingPushNotifier`.
  En attendant, les applis ouvertes attendent leurs messages en direct (« long polling »).
- Contrats de sous-traitance (DPA), registre des traitements, analyse d'impact (AIPD).
