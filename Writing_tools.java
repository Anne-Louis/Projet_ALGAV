import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

public class Writing_tools {

    // Buffer d'entier
    private int int_acc;
    private int acc_size;
    private final int MAX_REPRESENTATION = 8;

    // Stream
    private final OutputStream output;

    /**
     * Il faut penser à appeler la méthode close() pour fermer le stream
     */
    public Writing_tools(Path out) throws IOException {
        this.output = Files.newOutputStream(out);
    }

    /**
     * Écrit un entier c sur w bits avec gestion des représentations != 8 bits
     */
    public void ecrire_code(int c, int w) throws IOException {

        // On fait (1 << w) pour éviter d'utiliser Math.pow qui renvoie un flottant
        if(c >= (1 << w)){
            throw new RuntimeException("L'entier ne peut pas être représenté sur <" + w + "> bits.");
        }

        // Cas particulier : Notre buffer est vide et w est représenté sur 8bits
        if(w == 8 && acc_size == 0){
            output.write(c);
        }

        else if(acc_size + w > MAX_REPRESENTATION){
            // 1. On décale tout le monde de ce qui est possible
            int max_buffer_representation = MAX_REPRESENTATION - acc_size; // On peut uniquement décaler notre buffer jusqu'au max de la représentation
            int_acc <<= max_buffer_representation;

            int isolation_nbr_poids_fort = w - max_buffer_representation;
            int c_isole = c >> isolation_nbr_poids_fort;

            // 2. Remplissage du buffer avec les poids forts isolé de c.
            int_acc |= c_isole;

            // 3. Écriture (à partir d'ici, acc_size = MAX_REPRESENTATION)
            output.write(int_acc);
            int_acc = 0; // Remise à 0 du buffer
            acc_size = 0;

            // 4. Effacement des bits écrit sur le fichier, et écriture des bits de poids faible sur le buffer
            int c_faible = c & ((1 << isolation_nbr_poids_fort) - 1); // Masque 32bits
            ecrire_code(c_faible, isolation_nbr_poids_fort);

        } else {
            int_acc <<= w; // Décalage
            int_acc |= c; // Écriture des bits de c.
            acc_size += w;
        }
    }

    /**
     * Fermeture de l'input/output streams, tout en n'oubliant pas d'écrire le buffer avant fermeture
     */
    public void close() throws IOException {
        if(acc_size > 0){ // Si buffer encore plein
            output.write(int_acc << (MAX_REPRESENTATION - acc_size)); //Transformation poids faible en poids fort.
        }
        output.close();
    }

    public static void ecriture(Path fichier_txt, Path fichier_bin) {

        int MAX_REPRESENTATION_ECRITURE = 8;

        // C'est un try-with-resources, il utilise, lui-même close à la fin, inutile d'appeler close().
        try(
                InputStream input = Files.newInputStream(fichier_txt);
                OutputStream output = Files.newOutputStream(fichier_bin)
        ) {

            byte[] buffer_txt = new byte[MAX_REPRESENTATION_ECRITURE];

            int buffer_bin = 0;

            int octets_lu;
            while( (octets_lu = input.read(buffer_txt)) != -1 ) {

                if(octets_lu == MAX_REPRESENTATION_ECRITURE) {

                    for (byte b : buffer_txt) {
                        if (b == '0') {
                            buffer_bin <<= 1;
                        } else if (b == '1') {
                            // On décale, puis on ajoute 1 au bit de poids faible
                            buffer_bin <<= 1;
                            buffer_bin |= 1;
                        }
                        // Si le buffer contient d'autres bytes que '0' ou '1', on ignore le caractère
                    }
                    output.write(buffer_bin);
                    buffer_bin = 0;
                } else if( buffer_txt[0] == '0' || buffer_txt[0] == '1' ){

                    for(int i = 0; i < octets_lu; i++){
                        if(buffer_txt[i] == '0'){
                            buffer_bin <<= 1;
                        } else if(buffer_txt[i] == '1'){
                            buffer_bin <<= 1;
                            buffer_bin |= 1;
                        }
                    }

                    // L'InputStream compte l'EOF (\0A), pour être plus robuste et pas juste vérifier si c'est \0A,
                    // On va vérifier si le caractère final lu n'est pas un caractère valide.
                    // Si le caractère est bien un EOF, on compense le bourrage avec un 1 supplémentaire.
                    int compensation_eof = 0;
                    if(buffer_txt[octets_lu] != '0' || buffer_txt[octets_lu] != '1'){
                        compensation_eof = 1; // L'inputstream peut compter \0a comme caractère valide, pour permettre
                    }

                    buffer_bin <<= (MAX_REPRESENTATION_ECRITURE - octets_lu) + compensation_eof;
                    output.write(buffer_bin);
                    buffer_bin = 0;
                }
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
