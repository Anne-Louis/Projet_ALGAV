# Projet_ALGAV# Projet ALGAV : compression LZMW

Projet de l'UE ALGAV (M1 STL, Sorbonne Université). Implémentation d'un
compresseur et d'un décompresseur **LZMW** au bit près, avec un dictionnaire
stocké dans un trie.

## Langage et prérequis

- **Java 21** (testé avec OpenJDK 21.0.13). `javac` et `java` doivent être dans le `PATH`.
- **Bash** pour les scripts de lancement.

Vérifier l'installation :

```bash
java -version
javac -version
```

## Organisation du dépôt

```
.
├── README.md
├── algav_q1-q4.pdf            # réponses rédigées aux questions 1 à 4
├── compresseur/
│   ├── compresser             # script de lancement de la compression
│   ├── Compresseur.java       # algorithme LZMW (compression)
│   ├── Trie.java              # dictionnaire sous forme de trie
│   ├── Match.java             # résultat d'une recherche de plus long préfixe
│   └── Writing_tools.java     # écriture bit à bit du fichier .lzmw
└── decompresseur/
    ├── decompresser           # script de lancement de la décompression
    ├── Decompresseur.java     # algorithme LZMW (décompression)
    ├── TrieDecompresseur.java # trie utilisé pour détecter les doublons
    └── Reading_tools.java     # lecture bit à bit du fichier .lzmw
```

## Installation

Il n'y a rien à installer : chaque script compile lui-même les sources Java
au premier lancement. Il faut seulement rendre les scripts exécutables :

```bash
chmod +x compresseur/compresser decompresseur/decompresser
```

## Compression

```bash
./compresseur/compresser <fichier_entree> <fichier_sortie.lzmw> [b]
```

- `b` est le nombre maximal de bits par code, entre 9 et 24 (24 par défaut).
  Le dictionnaire est gelé quand il atteint sa taille maximale.
- Le fichier produit commence par un octet d'en-tête qui contient `b`, puis les
  codes écrits bit de poids fort en premier.

Le script se place dans le dossier `compresseur/` avant de lancer Java : les
chemins relatifs sont donc interprétés depuis `compresseur/`. **Utilisez des
chemins absolus**, par exemple avec `$PWD` :

```bash
./compresseur/compresser "$PWD/texte.txt" "$PWD/texte.lzmw"
./compresseur/compresser "$PWD/texte.txt" "$PWD/texte_b12.lzmw" 12
```

Les fichiers `.class` sont créés dans `compresseur/`.

## Décompression

```bash
./decompresseur/decompresser <fichier_entree.lzmw> <fichier_sortie>
```

Exemple :

```bash
./decompresseur/decompresser texte.lzmw texte_restaure.txt
```

- Les chemins relatifs fonctionnent normalement ici.
- Les classes compilées sont placées dans `decompresseur/build/` et ne sont
  recompilées que si un fichier `.java` a changé.
- Chaque exécution ajoute une ligne au fichier `decompression.txt` du
  répertoire courant :
  `entree;sortie;taille_entree;taille_sortie;temps_ms`.

## Vérifier un aller-retour

```bash
./compresseur/compresser "$PWD/texte.txt" "$PWD/texte.lzmw"
./decompresseur/decompresser texte.lzmw texte_restaure.txt
cmp texte.txt texte_restaure.txt && echo "Identiques"
```

## Tests

Les fichiers de test fournis (`tests_LZMW.zip` : `t1_vide` à `t6_gel`) se
vérifient ainsi, une fois l'archive décompressée dans `tests/` :

```bash
for t in t1_vide t2_a t3_abab t4_a20 t5_abracadabra t6_gel; do
  ./compresseur/compresser "$PWD/tests/$t.txt" "$PWD/$t.lzmw"
  cmp -s "$t.lzmw" "tests/$t.lzmw" && echo "$t compression OK"
  ./decompresseur/decompresser "tests/$t.lzmw" "$t.out"
  cmp -s "$t.out" "tests/$t.txt" && echo "$t décompression OK"
done
```
