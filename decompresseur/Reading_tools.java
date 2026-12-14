import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Outils de lecture au bit près (pendant de Writing_tools côté compresseur).
 *
 * Convention (section 1.7 du sujet) : on lit le fichier octet par octet, et chaque
 * octet est lu de son bit de poids fort vers son bit de poids faible.
 */
public class Reading_tools {

    // Tampon de bits : les bits lus mais pas encore consommés sont dans les poids faibles de bit_acc.
    // On utilise un long (64 bits) : on y garde au plus 7 bits restants + 24 bits demandés, donc pas de débordement.
    private long bit_acc;
    private int acc_size; // Nombre de bits valides dans bit_acc

    private final int MAX_REPRESENTATION = 8;

    // Stream (bufferisé : on ne lit jamais le disque bit par bit, ni même octet par octet)
    private final InputStream input;

    /**
     * Il faut penser à appeler la méthode close() pour fermer le stream
     */
    public Reading_tools(Path in) throws IOException {
        this.input = new BufferedInputStream(Files.newInputStream(in), 1 << 16);
        this.bit_acc = 0;
        this.acc_size = 0;
    }

    /**
     * Lit un entier écrit sur w bits (bit de poids fort en premier).
     * Renvoie -1 s'il reste moins de w bits dans le fichier : ces bits restants sont alors
     * les bits 0 de bourrage du dernier octet (il y en a au plus 7, et w >= 8).
     */
    public int lire_code(int w) throws IOException {

        if (w < 1 || w > 31) {
            throw new RuntimeException("Largeur de code invalide <" + w + ">.");
        }

        // 1. On remplit le tampon octet par octet jusqu'à avoir au moins w bits
        while (acc_size < w) {
            int octet = input.read();
            if (octet == -1) {
                return -1; // Fin du fichier : pas assez de bits pour un code complet
            }
            bit_acc = (bit_acc << MAX_REPRESENTATION) | octet; // Le nouvel octet arrive dans les poids faibles
            acc_size += MAX_REPRESENTATION;
        }

        // 2. Les w bits du code sont les w bits de poids fort du tampon
        int decalage = acc_size - w;
        int c = (int) (bit_acc >>> decalage);

        // 3. On efface du tampon les bits consommés (on ne garde que les 'decalage' bits de poids faible)
        bit_acc &= (1L << decalage) - 1;
        acc_size = decalage;

        return c;
    }

    /**
     * Renvoie true si les bits encore présents dans le tampon (bourrage) sont tous à 0.
     */
    public boolean bourrageNul() {
        return bit_acc == 0;
    }

    /**
     * Fermeture du stream
     */
    public void close() throws IOException {
        input.close();
    }

    /**
     * Question 5 : lit le fichier binaire et renvoie son contenu sous forme d'une chaîne de '0' et de '1'.
     */
    public static String lecture(Path fichier_bin) throws IOException {
        byte[] contenu = Files.readAllBytes(fichier_bin);
        StringBuilder bits = new StringBuilder(8 * contenu.length);

        for (byte b : contenu) {
            int octet = b & 0xFF; // byte est signé en Java : on le ramène dans [0, 255]
            for (int i = MAX_BITS_OCTET - 1; i >= 0; i--) { // Du bit de poids fort au bit de poids faible
                bits.append(((octet >> i) & 1) == 1 ? '1' : '0');
            }
        }
        return bits.toString();
    }

    private static final int MAX_BITS_OCTET = 8;

    /**
     * Usage : java Reading_tools fichier.bin  -> affiche le contenu du fichier en bits (question 5)
     */
    public static void main(String[] args) throws IOException {
        if (args.length != 1) {
            System.err.println("Usage : java Reading_tools <fichier.bin>");
            System.exit(1);
        }
        System.out.println(lecture(Path.of(args[0])));
    }
}
