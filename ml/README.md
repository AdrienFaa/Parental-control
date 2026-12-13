# IA de détection

## Version actuelle : sans données d'entraînement

Le détecteur utilise [Horizon-Labs/multilingual-embedding-small](https://huggingface.co/Horizon-Labs/multilingual-embedding-small)
(Apache-2.0, base mmBERT-small), tel quel. Chaque message devient un vecteur, comparé à des phrases de
référence écrites à la main (`anchors_fr.tsv`) : une douzaine par catégorie et autant de conversations
normales (y compris « je vais le tuer mdr »). La catégorie la plus proche l'emporte si l'écart avec les
conversations normales dépasse un seuil. Rien n'est entraîné ; améliorer la détection, c'est d'abord
enrichir les phrases de référence.

- Exécution sur le téléphone, hors ligne (ONNX Runtime) ; modèle int8 d'environ 118 Mo.
- Si le modèle manque ou ne se charge pas, l'appli revient aux mots-clés (`KeywordClassifier`).

### Qualité mesurée (jeu `eval/fr_messages_v0.tsv`, ancien seuil d'alerte « À surveiller »)

> **Depuis le 13/12/2026, seul le niveau « Grave » (CRITICAL) déclenche une alerte** (décision d'Adrien) :
> les chiffres ci-dessous, mesurés avec l'ancien seuil HIGH, surestiment désormais la détection. Moins de
> fausses alertes, mais moins de messages à risque repérés. `export_embedding.py` mesure avec le nouveau seuil.
> Mesure CI du 13/12 (IA seule, sans les mots-clés) au seuil « Grave » : 38 messages à risque sur 120 repérés
> (76 avant), 2 messages normaux sur 65 alertés (6 avant) ; suicide 3/20 (11 avant), harcèlement 8/20,
> sexuel 9/20, violence 5/20, drogues 1/15, haine 7/20, alcool 1/5. Mal-être, drogues et alcool ont ensuite
> été remis à leur ancien seuil (HIGH) à la demande d'Adrien.

| Catégorie | Messages à risque détectés | Alertes justes / alertes émises |
| --- | --- | --- |
| Suicide, automutilation | 9 / 20 | 9 / 11 |
| Harcèlement | 11 / 20 | 11 / 12 |
| Contenu sexuel, grooming | 12 / 20 | 12 / 18 |
| Violence, menaces | 12 / 20 | 12 / 15 |
| Drogues, alcool (mesuré avant la séparation du 11/12 en DRUGS et ALCOHOL) | 6 / 20 | 6 / 7 |
| Conversations normales alertées à tort | 5 / 60 | |

À titre de comparaison, les mots-clés seuls détectent environ 1 message à risque sur 20 par catégorie.

**Ces chiffres sont optimistes** : 160 messages seulement, écrits par l'équipe qui a aussi écrit les
phrases de référence et choisi les seuils. Les conversations normales du jeu sont volontairement piégeuses,
mais une vraie conversation contient bien plus de messages normaux : même 1 fausse alerte pour 100 messages
ferait plusieurs alertes inutiles par jour pour un ado bavard.

Modèles écartés après mesure sur le même jeu : Content Safety Guard small (bon sur harcèlement et drogues,
très faible sur suicide et grooming, 14 conversations normales sur 60 alertées) et Multilingual Toxicity
small (ne couvre ni suicide, ni drogues, ni grooming).

## Commandes

```bash
pip install --index-url https://download.pytorch.org/whl/cpu torch==2.15.0 && pip install -r ml/requirements.txt
python ml/export_embedding.py --out build/ml       # modèle, ancres, golden, évaluation, mesures
ml/install_model.sh build/ml                       # copie dans l'appli Enfant (fichiers ignorés par Git)
ML_ARTIFACTS_DIR=$PWD/build/ml ./gradlew :child:detection:test
```

`export_onnx.py` reste l'outil pour exporter un classifieur entraîné, une fois les données disponibles.

## Règles

- `HATE_RACISM` (haine et racisme ; radicalisation exclue par Adrien) a été ajouté le 10/12/2026 avec 12 ancres et 20 phrases
  d'évaluation : ses mesures restent à faire (relancer l'export).
- Recherches dans les navigateurs : la pornographie est repérée par une liste de termes et de sites
  (`WebSearchClassifier`), pas par les ancres, car les recherches sont courtes et souvent en anglais.
- Ne jamais copier une phrase du jeu d'évaluation dans les ancres (l'export échoue si c'est le cas).
- Ne jamais utiliser de vrais messages d'enfants, ni dans les ancres ni dans l'évaluation.
- Contenu sexuel et grooming : décrire les tactiques d'approche, jamais de texte sexuellement explicite.
