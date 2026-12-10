# Mesure de la batterie

Un émulateur ne sait pas mesurer la batterie : il faut un vrai téléphone.

Décision d'Adrien du 10/12/2026 : rien de plus à faire pour les testeurs qu'une capture d'écran, après
un jour ou deux d'usage normal. Message à leur envoyer :

> Petite demande : après un jour ou deux, pourriez-vous m'envoyer une capture de
> *Paramètres → Batterie → Utilisation de la batterie* (sur Samsung : *Entretien de l'appareil → Batterie*),
> là où l'on voit le pourcentage de « MisterCharles » / « MisterCharles Enfant » ? Merci !

Objectifs proposés : appli Enfant sous 3 % de la batterie par jour (problème au-delà de 5 %), appli Parent sous 3 %.
En cas de mauvais chiffre, les compteurs de l'écran debug « Tester l'IA » (section « Activité (test batterie) »)
aident à trouver la cause, sur un téléphone de l'équipe.

## Lire les résultats (pour l'équipe)

- **% de la batterie** pris par chaque appli : le chiffre principal, à comparer aux objectifs.
- **Compteurs d'activité** (appli Enfant) : ils expliquent un mauvais chiffre.
  - *Lectures d'écran* très proches des *Événements reçus* : le regroupement des événements ne joue pas.
  - Beaucoup de *Textes analysés* et peu de *Textes déjà vus* : le filtre des doublons ne joue pas.
  - *Chargements du modèle IA* supérieur à 1 ou 2 par jour : Android tue et relance l'appli, le modèle
    (~120 Mo) est relu à chaque fois.
  - *Temps total d'analyse* divisé par *Textes analysés* : temps moyen par texte (attendu : 3 à 12 ms).
  - *Requêtes au serveur* : attendu environ 2 par minute écran allumé, 4 par heure écran éteint.
- Les compteurs repartent de zéro si Android redémarre l'appli (ligne « Depuis le … » de l'écran).
- Téléphone du parent : sans notifications push (Firebase, prévu plus tard), l'appli reste en attente
  de messages en continu. Si c'est elle qui consomme trop, la solution est le push, pas un réglage.

## Garde-fous déjà dans le code (appli Enfant)

- Seules les applis suivies réveillent le service (liste fixe dans `accessibility_service_config.xml`) ;
  une appli désactivée par le parent ou un écran éteint ne déclenche aucune lecture (`CaptureSink.isWanted`).
- Les événements rapprochés (défilement, frappe) sont regroupés en une lecture d'écran au plus toutes les
  0,7 à 2 s (`CaptureThrottle`) ; la lecture ne parcourt que la partie visible, 2 000 éléments au plus.
- Un texte déjà vu n'est jamais réanalysé (`RecentTextFilter`, 2 000 empreintes, sans le texte).
- Les textes sans mots (heures, chiffres, émojis seuls) ne passent pas par l'IA (`DetectionPipeline.worthAnalyzing`).
- Le modèle IA n'est chargé qu'une fois par démarrage de l'appli (`LazyTextClassifier`).
- Écran éteint, la synchro avec le serveur passe d'une requête toutes les 25 s à une tous les quarts d'heure,
  et repart dès que l'écran se rallume (`ScreenOffPause`).
