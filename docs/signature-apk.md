# Signature fixe des APK de test

Android refuse de mettre à jour une appli si la nouvelle version n'est pas signée par la même clé.
Les APK de test sont donc signés avec **une clé fixe**, stockée dans deux secrets GitHub
(`SIGNING_KEYSTORE_BASE64`, `SIGNING_PASSWORD`). La clé n'est jamais dans le dépôt.

## Mise en place (une seule fois, par Adrien)

1. Onglet Actions > « Créer la clé de signature » > Run workflow.
2. Télécharger l'artefact `cle-de-signature-a-recopier` (valable 1 jour), ouvrir `valeurs-des-secrets.txt`.
3. Settings > Secrets and variables > Actions > New repository secret, deux fois : le nom, puis la valeur
   qui suit dans le fichier. Supprimer ensuite le fichier téléchargé.
4. Lancer « APK de test ». Dernière désinstallation nécessaire (l'ancienne clé était différente) ;
   ensuite, les mises à jour se font par-dessus.

## Builds locaux

Sans variables, Gradle garde la clé debug habituelle. Pour la même clé que la CI : définir
`SIGNING_KEYSTORE_FILE` (chemin du `.jks`) et `SIGNING_PASSWORD`, alias `mistercharles`.

## Perte de la clé

Il faudra en refaire une et tout désinstaller une fois. Pour la publication Play Store, une clé de
publication distincte sera à prévoir (Play App Signing).
