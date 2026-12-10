# Faire tester l'appli par des amis (serveur sur le PC)

Le serveur tourne sur votre PC Windows. Pour que les téléphones de vos amis le joignent depuis
n'importe où (4G, chez eux), on passe par un **tunnel gratuit** : Tailscale Funnel donne à votre PC
une adresse HTTPS fixe sur Internet, **sans rien ouvrir sur votre box**.

Tout ce qui passe par ce tunnel est déjà chiffré de bout en bout par les applis : ni Tailscale, ni
votre PC ne peuvent lire les alertes ou les messages.

---

## Partie 1 : pour vous (Adrien), une seule fois

### 1. Le tunnel (Tailscale Funnel, gratuit)

1. Créer un compte gratuit sur https://tailscale.com (offre « Personal »).
2. Installer **Tailscale pour Windows** et se connecter avec ce compte.
3. Ouvrir **PowerShell en administrateur** (clic droit sur Démarrer → « Terminal (administrateur) ») et taper :

   ```
   tailscale funnel --bg 8080
   ```

   La première fois, Tailscale affiche un lien pour autoriser Funnel et les certificats HTTPS :
   l'ouvrir, valider, puis relancer la commande.
4. Tailscale affiche l'adresse publique, du type **`https://nom-du-pc.tailXXXX.ts.net`**. Notez-la :
   c'est l'adresse du serveur, elle ne change pas. (Pour la revoir : `tailscale funnel status`.)

`--bg` garde le tunnel actif en arrière-plan, même après un redémarrage du PC. Pour l'arrêter : `tailscale funnel reset`.

### 2. Recevoir les codes de connexion par e-mail (recommandé)

Sans réglage, le code de connexion à 6 chiffres s'affiche dans la fenêtre du serveur et c'est vous
qui devez le transmettre à vos amis (par SMS, par exemple). Pour qu'ils le reçoivent directement par
e-mail, utilisez un compte d'envoi gratuit, par exemple **Brevo** (société française, 300 e-mails/jour
gratuits) :

1. Créer un compte sur https://www.brevo.com, puis dans *SMTP & API* récupérer l'identifiant et la
   clé SMTP. Valider l'adresse d'expéditeur.
2. Dans Android Studio : liste des configurations → **« Serveur local »** → *Edit Configurations…* →
   champ *Environment variables*, ajouter :

   ```
   SMTP_HOST=smtp-relay.brevo.com;SMTP_PORT=587;SMTP_USER=<identifiant>;SMTP_PASSWORD=<clé SMTP>;SMTP_FROM=<adresse validée>
   ```

   Ne jamais mettre ces valeurs dans le dépôt Git.
3. Au démarrage, le serveur affiche « Codes de connexion envoyés par e-mail ».

### 3. Fabriquer les deux applis à envoyer

Sur GitHub (dépôt Parental-control) : onglet **Actions** → **« APK de test »** → bouton
**Run workflow** → coller l'adresse Tailscale (`https://…ts.net`) → **Run workflow**.

Au bout d'environ 15 minutes, ouvrir l'exécution terminée et télécharger **apk-a-envoyer** (en bas
de la page). Le zip contient :

- `1-appli-parent.apk` : pour le téléphone du parent ;
- `2-appli-enfant.apk` : pour le téléphone surveillé (~200 Mo avec le détecteur IA).

Envoyez-les à vos amis (Google Drive, WeTransfer, WhatsApp…) avec la Partie 2 ci-dessous.

Si vous préférez fabriquer les APK sur votre PC : ajouter la ligne
`relayUrl=https://nom-du-pc.tailXXXX.ts.net` dans le fichier `C:\Users\<vous>\.gradle\gradle.properties`,
puis *Build → Build App Bundle(s) / APK(s) → Build APK(s)* dans Android Studio. L'appli Enfant n'aura
alors le détecteur IA que si vous l'avez installé (voir `ml/README.md`) ; sinon elle marche aux mots-clés.

### Pendant le test

- Le PC doit rester **allumé et éveillé**, avec le serveur lancé (« Serveur local » ▶) et Tailscale
  connecté. Régler la mise en veille sur « Jamais » le temps du test.
- Vérifier depuis votre téléphone (en 4G) : ouvrir `https://nom-du-pc.tailXXXX.ts.net/health`,
  la page doit afficher `ok`.
- Ce que votre PC garde : les e-mails des parents testeurs, des identifiants aléatoires et des paquets
  chiffrés. À la fin du test, arrêter le serveur et supprimer le dossier `server/data/`.

---

## Partie 2 : à envoyer à vos amis

> **Tester l'appli de contrôle parental (version de test)**
>
> Il y a deux applis : une pour le téléphone du parent, une pour le téléphone surveillé. Pour un
> premier essai, vous pouvez mettre les deux sur deux téléphones à vous (ou même sur le même).
> Si vous l'installez sur le téléphone de votre enfant, expliquez-lui ce que fait l'appli avant :
> elle le lui présente aussi et lui demande son accord.
>
> **1. Installer l'appli Parent** (`1-appli-parent.apk`)
> - Ouvrir le fichier sur le téléphone. Android demande d'autoriser l'installation depuis cette
>   source (Chrome, Drive, WhatsApp…) : accepter.
> - Si « Play Protect » affiche un avertissement : *Plus de détails* → *Installer quand même*.
>   C'est normal pour une appli de test qui ne vient pas du Play Store.
> - Ouvrir l'appli, saisir votre e-mail, puis le code à 6 chiffres reçu par e-mail
>   (ou envoyé par Adrien).
> - Ajouter un enfant : un **code à 6 chiffres** s'affiche, valable 10 minutes.
> - Pour recevoir les alertes rapidement, laisser l'appli ouverte en arrière-plan et la retirer de
>   l'économie de batterie : *Paramètres → Applis → appli Parent → Batterie → Sans restriction*.
>
> **2. Installer l'appli Enfant** (`2-appli-enfant.apk`) sur le téléphone surveillé
> - Installer comme ci-dessus.
> - Ouvrir l'appli, saisir le code à 6 chiffres affiché sur le téléphone du parent.
> - Un **nombre de vérification** (12 chiffres) s'affiche sur les deux téléphones. S'ils sont
>   identiques, valider sur le téléphone du parent.
> - Lire l'explication, donner son accord, puis activer la protection : Android ouvre les réglages
>   d'**Accessibilité** ; choisir l'appli et l'activer.
> - **Si l'option est grisée** (« paramètre restreint ») : *Paramètres → Applis → appli Enfant →
>   menu ⋮ en haut à droite → Autoriser les paramètres restreints*, puis recommencer.
>   Android le demande pour toute appli installée hors du Play Store.
>
> **3. Essayer**
> - Sur le téléphone surveillé, dans WhatsApp, Instagram, Snapchat ou TikTok, envoyer ou recevoir
>   un message inquiétant inventé (par exemple sur le harcèlement).
> - Le parent reçoit une alerte : type, gravité, appli, heure. Il peut demander à **voir le message**
>   ou envoyer une demande pré-écrite **« En discuter »**, à laquelle l'enfant répond d'un bouton.
>
> **À savoir**
> - Version de test : le serveur tourne chez Adrien. S'il est éteint, les alertes attendent sur le
>   téléphone et partent dès qu'il revient.
> - Les messages ne quittent le téléphone surveillé que chiffrés, et seulement si le parent demande
>   à voir le message déclencheur. Il est effacé au bout de 30 jours.
> - Pour une nouvelle version : désinstaller l'ancienne appli avant d'installer la nouvelle.
> - Pour tout arrêter : supprimer l'enfant dans l'appli Parent, puis désinstaller les deux applis.

---

## Limites connues de cette version de test

- **Notifications du parent** : sans service de notification (Firebase, prévu plus tard), l'appli
  Parent reçoit les alertes tant qu'elle tourne en arrière-plan. Si Android la ferme, les alertes
  arrivent à sa prochaine ouverture.
- **Mises à jour** : chaque fabrication est signée avec une clé de test différente, d'où la
  désinstallation nécessaire avant chaque nouvelle version.
- **Un seul téléphone parent** par compte pour l'instant.
