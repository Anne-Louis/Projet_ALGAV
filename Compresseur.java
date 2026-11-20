import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

public class Compresseur {

    private final Path in;
    private final Path out;
    private final Trie dict;

    /**
     * Constructeur de Compresseur : initialise le dictionnaire vide
     */
    public Compresseur(Path in, Path out) throws IOException {
        this.dict = new Trie();
        this.in = in;
        this.out = out;
    }

    /**
     * Constructeur de Compresseur : initialise le dictionnaire vide
     */
    public Compresseur(Path in, Path out, int b) throws IOException {
        this.dict = new Trie(b);
        this.in = in;
        this.out = out;
    }

    /**
     * Algo de compression LZMW
     */
    public void execute() throws IOException {

        // Initialisation de l'écriture
        Writing_tools writer = new Writing_tools(out);

        // Initialisation de l'algorithme
        dict.initialisation();
        byte[] P = new byte[0];
        InputStream stream = new BufferedInputStream(Files.newInputStream(in));

        // Déroulement de l'algorithme
        stream.mark(1); // Flag de vérification EOF
        int s_read = stream.read();

        // Header de fichier sur 8bits
        writer.ecrire_code(dict.getVALUE_B(), 8);

        while(s_read != -1){

            stream.reset(); // Retour à l'octet précédent pour la lecture du Trie

            Match M = dict.getLongestPrefix(stream);
            int log2D = (int) Math.ceil(Math.log(dict.getLength()) / Math.log(2));
            writer.ecrire_code(M.code(), log2D);

            byte[] PM = concatenation(P, M.prefix());
            if (P.length != 0 && !dict.dictionaryIsFull() && !dict.wordInDictionary(PM)) {
                dict.add(PM, dict.getLength());
            }

            P = M.prefix();

            stream.mark(1);
            s_read = stream.read();
        }

        // Fermeture des streams
        writer.close();
        stream.close();

    }

    private static byte[] concatenation(byte[] P, byte[] M){
        int newSize = P.length + M.length;
        byte[] concat = Arrays.copyOf(P, newSize);
        int cursor = P.length;

        for (byte b : M) {
            concat[cursor] = b;
            cursor += 1;
        }
        return concat;
    }


    /**
     * Lanceur de l'algorithme
     */
    public static void main(String[] args) throws Exception {

        try {
            if (args.length == 2 || args.length == 3) {
                Path input_url = Path.of(args[0]).toAbsolutePath().normalize();
                Path output_url = Path.of(args[1]).toAbsolutePath().normalize();

                Compresseur compresseur;

                if (args.length == 2) {
                    compresseur = new Compresseur(input_url, output_url);
                } else {
                    int b = Integer.parseInt(args[2]);
                    compresseur = new Compresseur(input_url, output_url, b);
                }

                compresseur.execute();

            } else {
                throw new RuntimeException("Nombre d'arguments invalide");
            }
        } catch (Exception e) {
            System.err.println("[ERROR] cause : " + e.getCause() + " / message : " + e.getMessage() + "/END/");
            throw new Exception(e.getCause());
        }
    }
}
