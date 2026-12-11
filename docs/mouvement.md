# Règles de mouvement de l'appli Parent (V2)

Validées par Adrien le 11/12/2026 à partir de la maquette animée « MisterCharles V2 · maquette animée appli Parent »,
puis effet par effet sur des animations tirées de l'appli (`MotionScreenshots`).

**Principe : les écrans ne changent pas.** Mise en page, textes et couleurs restent ceux de la V1. La V2 n'ajoute
que du mouvement. **L'appli Enfant n'est pas concernée** : tout le code est dans `app-parent/.../ui/motion/`.
`core/ui` n'a reçu qu'un paramètre optionnel (`AppScreen(background = …)`), sans effet sur l'appli Enfant.

## Valeurs (dans `Motion`)

| Quoi | Valeur |
|---|---|
| Entrée d'un élément | fondu + montée de 10 dp, 500 ms, courbe `Motion.Enter` (cubic-bezier .2,.8,.2,1) |
| Cascade d'une liste | 60 ms entre deux lignes |
| Changement d'écran | glissé de 28 dp + fondu, 340 ms ; depuis la droite en avant, depuis la gauche au retour |
| Appui | rétrécissement à 97 %, 120 ms |
| Rebonds (filtre, onglets) | ressort, amortissement 0,62 à 0,68 |

## L'effet signature : les gouttes (`DropWave`)

Un disque **plein** naît au centre en turquoise `#11E5D5`, grandit et pâlit en **8 nuances** jusqu'au presque blanc,
puis s'efface. Exception voulue par Adrien à la règle « pas d'aplats ». Jamais de traits ni d'anneaux.

| Où | Taille | Rythme |
|---|---|---|
| Accueil, derrière le titre | 1 000 dp | une goutte toutes les 3,6 s, chacune dure 10,8 s, en continu |
| Liste vide, filtre « Toutes » | 560 dp | une toutes les 2,8 s, chacune 8,4 s |
| Point « non lu », filtre « Toutes » | 32 dp (ne touche pas le texte) | deux gouttes, trois fois, puis plus rien |
| Filtre « À lire » | **aucune goutte** | |

## Autres effets

- Accueil : titre mot par mot, puis le texte, puis le bouton.
- Filtre Toutes / À lire : le fond turquoise pâle glisse d'une pastille à l'autre.
- Onglets du bas : le trait turquoise glisse.
- Détail d'une alerte : contenu en cascade, numéro d'aide chiffre par chiffre, trait turquoise en haut de l'encadré,
  confirmation qui se déroule, message qui passe du flou au net (flou à partir d'Android 12).
- Réglages : lignes de section qui se dessinent, réglages en cascade.

## Interdits

- Jamais d'animation en boucle sur l'orange `#FEC000` (une alerte grave ne clignote pas).
- Rien qui retarde une information grave : les entrées durent moins d'une seconde.
- Le message déclencheur n'est jamais gardé pour une animation de sortie (règle de vie privée inchangée).
- Pas de nouvel écran, de nouveau texte ou de nouvelle couleur au nom de l'animation.

## Accessibilité et téléphones modestes

- Réglage Android « Supprimer les animations » (échelle d'animation à 0) : `LocalReducedMotion`. Plus aucun mouvement,
  plus aucune goutte, les écrans s'affichent directement dans leur état final.
- Les lecteurs d'écran lisent le titre de l'accueil et le numéro d'aide d'un bloc.
- Animations par `graphicsLayer` et dessin direct (pas de recomposition à chaque image), gouttes arrêtées hors écran.

## Vérifier

```bash
./gradlew :app-parent:testDebugUnitTest                      # DropWaveTest (nuances, rythmes)
SCREENSHOTS_DIR=/tmp/captures ./gradlew :app-parent:testDebugUnitTest --tests '*MotionScreenshots*'
# images successives dans /tmp/captures/motion/<effet>/, à assembler en GIF pour validation
```
