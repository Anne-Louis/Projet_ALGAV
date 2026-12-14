import java.io.BufferedOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;

public class Decompresseur {

    /*
       1. Infos :

     Le décompresseur lit les codes un par un, écrit la phrase correspondante, puis fait EXACTEMENT
     le même ajout que le compresseur (P·M, avec le même test de doublon et le même gel à 2^b).

     2. Structures de données :

       a) Le texte reconstruit est gardé en mémoire (tableau 'texte'). Toute entrée ajoutée P·M est un
          facteur du texte déjà décodé (P puis M ont été écrits l'un après l'autre). On représente donc
          une entrée du dictionnaire par (position, longueur) dans 'texte' : 8 octets par entrée, et
          décoder un code revient à recopier un morceau du texte déjà décodé (System.arraycopy).
          Les 256 entrées initiales (un octet) n'ont pas de position : la phrase du code v est l'octet v.

       b) Pour le test « P·M ∉ D » (doublons), on maintient aussi un trie (classe TrieDecompresseur, codée
          comme celui du compresseur : 4 tableaux étiquette, valeur, premier fils, frère suivant). On garde en plus,
          pour chaque code, l'indice de son nœud dans le trie (code_vers_noeud). Ainsi, pour ajouter P·M,
          on part directement du nœud de P et on ne descend que le long de M : O(|M|) au lieu de O(|P|+|M|).
     */

    private final Path in;
    private final Path out;

    // Texte reconstruit
    private byte[] texte;
    private int texte_length;

    // Dictionnaire : pour chaque code >= 256, sa position et sa longueur dans 'texte'
    private int[] entree_pos;
    private int[] entree_len;
    private int[] code_vers_noeud; // Nœud du trie correspondant à chaque code
    private int dict_length; // |D|

    // Trie pour le test de doublon
    private TrieDecompresseur trie;

    // Statistiques
    private int nb_codes;
    private int value_b;

    public Decompresseur(Path in, Path out) {
        this.in = in;
        this.out = out;
    }

    /**
     * Algo de décompression LZMW
     */
    public void execute() throws IOException {

        Reading_tools reader = new Reading_tools(in);

        try {
            // 1. Lecture de l'en-tête : la valeur de b sur 8 bits
            int b = reader.lire_code(8);
            if (b == -1) {
                throw new RuntimeException("Fichier compressé vide : l'octet d'en-tête (b) est absent.");
            }
            if (b < 9 || b > 24) {
                throw new RuntimeException("En-tête invalide : b = " + b + " (attendu entre 9 et 24).");
            }
            this.value_b = b;
            final int MAX_DICT_SIZE = 1 << b; // 2^b : au-delà, le dictionnaire est gelé

            // 2. Initialisation : D contient les 256 octets, P = ε
            initialisation();
            int P_code = -1; // -1 représente ε (pas de phrase précédente)
            int P_pos = 0;   // Position de P dans le texte reconstruit
            int P_len = 0;

            // 3. Boucle principale : un code par tour
            while (true) {

                // Largeur du code : ceil(log2 |D|), avec |D| AVANT l'ajout de cette étape
                int w = ceilLog2(dict_length);
                int c = reader.lire_code(w);

                if (c == -1) {
                    break; // Il reste moins de w bits : ce sont les bits de bourrage, c'est la fin.
                }
                if (c >= dict_length) {
                    throw new RuntimeException("Code " + c + " absent du dictionnaire (|D| = " + dict_length + ") : fichier corrompu.");
                }
                nb_codes += 1;

                // 3a. On écrit la phrase M de code c à la fin du texte
                int M_pos = texte_length;
                int M_len = ecrirePhrase(c);

                // 3b. Même ajout que le compresseur : P·M, si P ≠ ε, si D n'est pas gelé, et si P·M n'est pas un doublon
                if (P_code != -1 && dict_length < MAX_DICT_SIZE) {
                    ajouter(P_code, P_pos, P_len, M_pos, M_len);
                }

                // 3c. P ← M
                P_code = c;
                P_pos = M_pos;
                P_len = M_len;
            }

            if (!reader.bourrageNul()) {
                System.err.println("[WARNING] Les bits de bourrage ne sont pas tous à 0.");
            }
        } finally {
            reader.close();
        }

        // 4. Écriture du texte reconstruit dans le fichier de sortie
        try (OutputStream output = new BufferedOutputStream(Files.newOutputStream(out), 1 << 16)) {
            output.write(texte, 0, texte_length);
        }
    }

    /**
     * Initialise le dictionnaire avec les 256 octets (l'octet v a le code v), et les tableaux.
     */
    private void initialisation() {
        int taille_initiale = 1024;

        texte = new byte[taille_initiale];
        texte_length = 0;

        entree_pos = new int[taille_initiale];
        entree_len = new int[taille_initiale];
        code_vers_noeud = new int[taille_initiale];

        trie = new TrieDecompresseur(); // Contient déjà les 256 octets
        dict_length = 0;
        nb_codes = 0;

        for (int v = 0; v < 256; v++) {
            code_vers_noeud[v] = trie.noeudOctet(v);
            entree_len[v] = 1;
            dict_length += 1;
        }
    }

    /**
     * Recopie à la fin du texte la phrase de code c. Renvoie sa longueur.
     */
    private int ecrirePhrase(int c) {
        int len = entree_len[c];
        assurerTailleTexte(texte_length + len);

        if (c < 256) {
            texte[texte_length] = (byte) c;
        } else {
            // La phrase est un facteur du texte déjà décodé, entièrement avant texte_length : pas de chevauchement.
            System.arraycopy(texte, entree_pos[c], texte, texte_length, len);
        }
        texte_length += len;
        return len;
    }

    /**
     * Ajoute P·M au dictionnaire s'il n'y est pas déjà (P·M se trouve à texte[P_pos .. P_pos + P_len + M_len[).
     */
    private void ajouter(int P_code, int P_pos, int P_len, int M_pos, int M_len) {

        // On part du nœud de P (accès direct grâce à code_vers_noeud) et on descend le long des octets de M.
        int noeud = code_vers_noeud[P_code];
        for (int i = M_pos; i < M_pos + M_len; i++) {
            noeud = trie.descendre(noeud, texte[i]); // Crée les nœuds manquants (non valides pour l'instant)
        }

        // Doublon : le dernier nœud est déjà une entrée, on n'ajoute rien (et on ne consomme pas de code).
        if (trie.estValide(noeud)) {
            return;
        }

        // Nouvelle entrée de code |D|
        int code = dict_length;
        assurerTailleDico(code + 1);
        trie.valider(noeud, code);
        code_vers_noeud[code] = noeud;
        entree_pos[code] = P_pos;
        entree_len[code] = P_len + M_len;
        dict_length += 1;
    }

    /**
     * Agrandit (en doublant) les tableaux du dictionnaire pour pouvoir stocker 'taille' entrées
     */
    private void assurerTailleDico(int taille) {
        if (taille > entree_pos.length) {
            int nouvelle = Math.max(taille, 2 * entree_pos.length);
            entree_pos = Arrays.copyOf(entree_pos, nouvelle);
            entree_len = Arrays.copyOf(entree_len, nouvelle);
            code_vers_noeud = Arrays.copyOf(code_vers_noeud, nouvelle);
        }
    }

    /**
     * Agrandit (en doublant) le tableau du texte pour pouvoir stocker 'taille' octets
     */
    private void assurerTailleTexte(int taille) {
        if (taille < 0) {
            throw new RuntimeException("Texte décompressé trop grand (plus de 2 Gio).");
        }
        if (taille > texte.length) {
            long nouvelle = Math.max((long) taille, 2L * texte.length);
            texte = Arrays.copyOf(texte, (int) Math.min(nouvelle, Integer.MAX_VALUE - 8));
        }
    }

    /**
     * ceil(log2(x)) pour x >= 1, en entiers (évite les erreurs d'arrondi de Math.log)
     */
    static int ceilLog2(int x) {
        return 32 - Integer.numberOfLeadingZeros(x - 1);
    }

    public int getTexteLength() { return texte_length; }
    public int getNbCodes() { return nb_codes; }
    public int getDictLength() { return dict_length; }
    public int getTrieNodes() { return trie.getNbNoeuds(); }
    public int getValueB() { return value_b; }

    /**
     * Lanceur de l'algorithme : java Decompresseur fichier.lzmw fichier.txt
     */
    public static void main(String[] args) {

        if (args.length != 2) {
            System.err.println("Usage : decompresser <fichier_compresse.lzmw> <fichier_sortie>");
            System.exit(1);
        }

        try {
            Path input_url = Path.of(args[0]).toAbsolutePath().normalize();
            Path output_url = Path.of(args[1]).toAbsolutePath().normalize();

            Decompresseur decompresseur = new Decompresseur(input_url, output_url);

            long debut = System.nanoTime();
            decompresseur.execute();
            double temps_ms = (System.nanoTime() - debut) / 1_000_000.0;

            // Ligne du journal : in;out;taille_in;taille_out;temps_ms (noms tels que passés en argument)
            long taille_in = Files.size(input_url);
            long taille_out = Files.size(output_url);
            String ligne = String.format(Locale.ROOT, "%s;%s;%d;%d;%.3f",
                    args[0], args[1], taille_in, taille_out, temps_ms);

            // Ajout à la fin de decompression.txt, dans le répertoire courant
            try (PrintWriter journal = new PrintWriter(new FileWriter("decompression.txt", true))) {
                journal.print(ligne + "\n");
            }

        } catch (Exception e) {
            System.err.println("[ERROR] " + e.getMessage());
            System.exit(1);
        }
    }
}
