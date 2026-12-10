# Serveur chez Scaleway (Paris)

Le relais tourne sur la plus petite machine de Scaleway, à Paris. Tout est automatique : GitHub crée la
machine, installe le serveur, met en place le HTTPS et fabrique les applis avec la bonne adresse.

**Coût estimé** (facturé à l'heure, sans engagement) : environ **4 € par mois** (machine STARDUST1-S
~0,50 €, adresse IP ~3 €, stockage de l'image quelques centimes). Si la STARDUST1-S est en rupture
de stock, GitHub prend la DEV1-S, environ 10 € par mois. Pour arrêter de payer : voir « Tout
supprimer » en bas.

---

## Ce que vous avez à faire (une seule fois, ~15 minutes)

### 1. Compte Scaleway

1. Créer un compte sur https://console.scaleway.com (particulier, adresse e-mail, téléphone).
2. Ajouter un moyen de paiement (carte bancaire) quand la console le demande. Scaleway peut demander
   une vérification d'identité.

### 2. Clé d'API Scaleway

1. Dans la console : menu en haut à droite (votre nom) → **API keys** (ou *IAM → API keys*).
2. **Generate API key** → « Myself (IAM user) » → description `github` → pas d'expiration ou 1 an
   → **Generate API key**.
3. Garder la page ouverte : elle affiche l'**Access Key ID** et la **Secret Key** (la Secret Key ne
   s'affiche qu'une fois).
4. Récupérer aussi l'**identifiant du projet** : menu *Project Dashboard* → *Settings* → **Project ID**
   (de la forme `1a2b3c4d-…`).

### 3. Mot de passe d'application Gmail (pour envoyer les codes de connexion)

Les codes de connexion partent depuis votre adresse Gmail :

1. Activer la validation en deux étapes sur votre compte Google si ce n'est pas déjà fait.
2. Ouvrir https://myaccount.google.com/apppasswords, nom `relais`, **Créer**.
3. Google affiche un mot de passe de 16 lettres : c'est lui qu'il faut copier.

### 4. Coller ces valeurs dans GitHub

Ouvrir https://github.com/AdrienFaa/Parental-control/settings/secrets/actions/new et créer, une par une
(champ *Name*, puis *Secret*, puis **Add secret**) :

| Name | Secret |
|---|---|
| `SCW_ACCESS_KEY` | l'Access Key ID Scaleway |
| `SCW_SECRET_KEY` | la Secret Key Scaleway |
| `SCW_PROJECT_ID` | le Project ID Scaleway |
| `SMTP_USER` | votre adresse Gmail |
| `SMTP_PASSWORD` | le mot de passe d'application Gmail (16 lettres) |

Ces valeurs restent chiffrées chez GitHub : personne (ni Claude) ne peut les relire.

C'est tout. Prévenez Claude : il lance la création du serveur et vérifie qu'il répond.

---

## Ce qui se passe ensuite (fait par Claude ou par vous, un clic)

1. **Actions → « Serveur Scaleway » → Run workflow → `deployer`.** Environ 10 minutes la première fois.
   Le résumé affiche l'adresse du serveur, du type `https://51-15-12-34.sslip.io`.
2. **Actions → « APK de test » → Run workflow** (laisser l'adresse vide). Environ 15 minutes.
   Télécharger **apk-a-envoyer** et l'envoyer aux amis avec la Partie 2 de `docs/test-entre-amis.md`.

Pour mettre à jour le serveur après une modification du code : relancer « Serveur Scaleway » →
`deployer`. Les comptes et les appairages sont conservés.

## Tout supprimer (arrêter de payer)

**Actions → « Serveur Scaleway » → Run workflow → `supprimer`.** La machine, son adresse IP, son disque et
l'image sont effacés : plus rien n'est facturé pour le relais. Les applis déjà installées ne
fonctionneront plus. Vous pouvez ensuite fermer le compte Scaleway si vous le souhaitez.

## Ce que le serveur garde

Les e-mails des parents, des identifiants aléatoires d'appareils, des clés publiques et des paquets
chiffrés effacés à la lecture ou après 30 jours. Ni prénom, ni texte lisible. Le HTTPS est fourni par
Let's Encrypt via l'adresse `sslip.io` (service gratuit qui fait correspondre le nom à l'adresse IP).

## Détails techniques

- `.github/workflows/deploy-scaleway.yml` : image Docker du serveur poussée dans le registre privé
  Scaleway (`fr-par`), instance Ubuntu créée avec `deploy/scaleway/` (cloud-init), configuration
  (adresse, image, SMTP) passée par les *user data* de l'instance et relue à chaque démarrage.
- L'instance lit le registre avec une clé dédiée en lecture seule (application IAM `relais-lecture-registre`),
  pas avec votre clé.
- Base SQLite dans un volume Docker de l'instance (`relay-data`). Pas de sauvegarde : c'est un serveur de test.
