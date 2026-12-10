# Contrôle parental (nom provisoire)

Application Android de contrôle parental, pensée pour l'Europe (RGPD) : elle alerte le parent
**uniquement en cas de problème grave** (suicide ou automutilation, harcèlement, contenu sexuel ou
grooming, violence, drogues ou alcool), avec une analyse faite sur le téléphone de l'enfant.

Deux applis dans ce dépôt :

- `app-child` : installée sur le téléphone de l'enfant (capture et analyse).
- `app-parent` : installée sur le téléphone du parent (alertes).

## Lancer le projet

Ouvrir le dossier dans Android Studio (version récente compatible AGP 9.5), puis lancer
`app-child` ou `app-parent`. En ligne de commande :

```bash
./gradlew test            # tests unitaires
./gradlew assembleDebug   # APK debug des deux applis
```

Les règles de travail et l'architecture sont décrites dans [CLAUDE.md](CLAUDE.md).
