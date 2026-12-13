# Faire tester l'appli par des amis

Le relais tourne chez Scaleway, à Paris (voir [`serveur-scaleway.md`](serveur-scaleway.md) pour le
créer, environ 4 € par mois, sans engagement). Tout ce qui y passe est chiffré de bout en bout par les
applis : ni Scaleway, ni personne d'autre ne peut lire les alertes ou les messages.

---

## Partie 1 : pour vous (Adrien)

1. Créer le serveur une fois : [`serveur-scaleway.md`](serveur-scaleway.md).
2. Sur GitHub : **Actions → « APK de test » → Run workflow** (laisser l'adresse vide).
   Au bout d'environ 15 minutes, télécharger **apk-a-envoyer** en bas de la page. Le zip contient :
   - `1-appli-parent.apk` : pour le téléphone du parent ;
   - `2-appli-enfant.apk` : pour le téléphone surveillé (~200 Mo avec le détecteur IA).
3. Faire un essai complet sur deux de vos téléphones, puis envoyer les deux fichiers à vos amis
   (Google Drive, WeTransfer, WhatsApp…) avec la Partie 2 ci-dessous.

Le serveur sur votre PC (`server/README.md`) reste utile pour tester avec l'émulateur d'Android Studio.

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
>   (regarder dans les spams s'il n'arrive pas).
> - Ajouter un enfant : un **code à 6 chiffres** s'affiche, valable 10 minutes.
> - Pour recevoir les alertes rapidement, laisser l'appli ouverte en arrière-plan et la retirer de
>   l'économie de batterie : *Paramètres → Applis → appli Parent → Batterie → Sans restriction*.
>
> **2. Installer l'appli Enfant** (`2-appli-enfant.apk`) sur le téléphone surveillé
> - Installer comme ci-dessus.
> - Ouvrir l'appli **MisterCharles Enfant**, lire l'explication et donner son accord.
>   (Les APK fabriqués avant le 12/12 ajoutaient une 2e icône « Tester l'IA » : c'est un écran de test,
>   pas l'appli. La nouvelle version la retire.)
> - Donner les deux autorisations, sur un seul écran : les notifications (une petite fenêtre), puis
>   l'**Accessibilité** (Android ouvre ses réglages ; choisir « Protection des messages » et l'activer).
>   L'appli revient d'elle-même ensuite.
> - Saisir enfin le code à 6 chiffres affiché sur le téléphone du parent. Un **nombre de vérification**
>   (12 chiffres) s'affiche sur les deux téléphones : s'ils sont identiques, valider sur le téléphone du parent.
> - **Si l'option est grisée** (« paramètre restreint ») : *Paramètres → Applis → appli Enfant →
>   menu ⋮ en haut à droite → Autoriser les paramètres restreints*, puis recommencer.
>   Android le demande pour toute appli installée hors du Play Store.
>
> **3. Essayer**
> - Sur le téléphone surveillé, dans WhatsApp, Instagram, Snapchat ou TikTok, envoyer ou recevoir
>   un message inquiétant inventé (par exemple sur le harcèlement).
> - Ou, dans Chrome (même en navigation privée), Samsung Internet, Firefox, Edge, Opera ou Brave,
>   valider une recherche inquiétante. L'alerte part une fois la recherche validée, pas pendant la frappe.
>   Même chose avec la recherche de l'appli YouTube.
> - Installer un navigateur que l'appli ne lit pas (par exemple DuckDuckGo) : le parent reçoit
>   « Navigateur non surveillé ».
> - Le parent reçoit une alerte : type, gravité, appli, heure. Il peut demander à **voir le message**
>   ou envoyer une demande pré-écrite **« En discuter »**, à laquelle l'enfant répond d'un bouton.
>
> **À savoir**
> - Version de test : le serveur est hébergé en France (Scaleway, Paris). S'il est arrêté, les alertes
>   attendent sur le téléphone et partent dès qu'il revient.
> - Les messages ne quittent le téléphone surveillé que chiffrés, et seulement si le parent demande
>   à voir le message déclencheur. Il est effacé au bout de 30 jours.
> - Nouvelle version : installer par-dessus, sans désinstaller (clé fixe, voir docs/signature-apk.md).
> - Pour tout arrêter : supprimer l'enfant dans l'appli Parent, puis désinstaller les deux applis.

---

## Limites connues de cette version de test

- **Notifications du parent** : sans service de notification (Firebase, prévu plus tard), l'appli
  Parent reçoit les alertes tant qu'elle tourne en arrière-plan. Si Android la ferme, les alertes
  arrivent à sa prochaine ouverture.
- **Mises à jour** : toutes les versions sont signées par la même clé fixe (`docs/signature-apk.md`) :
  installer par-dessus suffit, sans désinstaller ni refaire l'appairage.
- **Un seul téléphone parent** par compte pour l'instant.
