import java.util.Arrays;

/**
 * Trie utilisé par le décompresseur, uniquement pour le test « P·M ∈ D » (doublons).
 *
 * Même représentation compacte que le Trie du compresseur : 4 tableaux indexés par le numéro de nœud
 *   — character   : étiquette (octet) de l'arête qui mène au nœud
 *   — node_value  : code de l'entrée si le nœud est valide, -1 sinon
 *   — firstChild  : indice du premier fils (-1 si aucun)
 *   — nextBrother : indice du frère suivant (-1 si aucun)
 * soit 13 octets par nœud.
 *
 * Différences avec le Trie du compresseur :
 *   — les tableaux commencent petits et doublent à la demande (pas de réservation de 2^b nœuds d'un coup) ;
 *   — on manipule directement des indices de nœuds : le décompresseur garde le nœud de chaque code,
 *     ce qui permet de reprendre la descente au nœud de P sans repasser par la racine.
 */
public class TrieDecompresseur {

    private byte[] character;
    private int[] node_value;
    private int[] firstChild;
    private int[] nextBrother;
    private int trie_usage; // Nombre de nœuds utilisés (racine comprise)

    public static final int ROOT = 0;

    /**
     * Crée le trie avec la racine et ses 256 fils (les 256 octets, l'octet v ayant le code v).
     * Après construction, le nœud de l'octet v est v + 1 (voir noeudOctet).
     */
    public TrieDecompresseur() {
        int taille_initiale = 1024;

        character = new byte[taille_initiale];
        node_value = new int[taille_initiale];
        firstChild = new int[taille_initiale];
        nextBrother = new int[taille_initiale];
        Arrays.fill(firstChild, -1);
        Arrays.fill(nextBrother, -1);
        Arrays.fill(node_value, -1);

        trie_usage = 1; // Juste ROOT

        for (int v = 0; v < 256; v++) {
            int noeud = newNode((byte) v, ROOT);
            node_value[noeud] = v;
        }
    }

    /**
     * Indice du nœud de l'entrée initiale de code v (0 <= v < 256)
     */
    public int noeudOctet(int v) {
        return v + 1;
    }

    /**
     * Renvoie le fils de 'noeud' étiqueté par 'octet', en le créant (non valide) s'il n'existe pas.
     */
    public int descendre(int noeud, byte octet) {
        int fils = findChild(noeud, octet);
        if (fils == -1) {
            fils = newNode(octet, noeud);
        }
        return fils;
    }

    /**
     * Renvoie true si le nœud correspond à une entrée du dictionnaire
     */
    public boolean estValide(int noeud) {
        return node_value[noeud] != -1;
    }

    /**
     * Rend le nœud valide avec le code donné
     */
    public void valider(int noeud, int code) {
        if (node_value[noeud] != -1) {
            throw new RuntimeException("Impossible de modifier le code d'une entrée du dictionnaire.");
        }
        node_value[noeud] = code;
    }

    /**
     * Nombre de nœuds du trie (racine comprise) : utile pour l'étude expérimentale (question 3)
     */
    public int getNbNoeuds() {
        return trie_usage;
    }

    /**
     * Création d'un nœud (non valide) fils de parent, étiqueté par c. Renvoie son indice.
     */
    private int newNode(byte c, int parent) {
        if (trie_usage >= character.length) {
            growTrie();
        }
        int noeud = trie_usage;
        character[noeud] = c;
        node_value[noeud] = -1;
        firstChild[noeud] = -1;
        // Insertion en tête de la liste des fils du parent
        nextBrother[noeud] = firstChild[parent];
        firstChild[parent] = noeud;
        trie_usage += 1;
        return noeud;
    }

    // Prend en paramètre l'index du parent et l'étiquette de l'enfant, renvoie l'index de l'enfant s'il existe, -1 sinon.
    private int findChild(int parent, byte value) {
        int child = firstChild[parent];
        while (child != -1) {
            if (character[child] == value) {
                return child;
            }
            child = nextBrother[child];
        }
        return -1;
    }

    /**
     * Double la taille des tableaux du trie
     */
    private void growTrie() {
        int ancienne = character.length;
        int nouvelle = 2 * ancienne;
        character = Arrays.copyOf(character, nouvelle);
        node_value = Arrays.copyOf(node_value, nouvelle);
        firstChild = Arrays.copyOf(firstChild, nouvelle);
        nextBrother = Arrays.copyOf(nextBrother, nouvelle);
        Arrays.fill(node_value, ancienne, nouvelle, -1);
        Arrays.fill(firstChild, ancienne, nouvelle, -1);
        Arrays.fill(nextBrother, ancienne, nouvelle, -1);
    }
}
