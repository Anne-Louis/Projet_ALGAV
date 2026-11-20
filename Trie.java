import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

public class Trie {

    /*

       1. Infos :

     Pour éviter de devoir utiliser des HashMap qui finira par saturer la mémoire, on va implémenter un algo de trie (arbre préfixe).

     On va donc maintenir 4 tableaux.

     On va avoir :
         — character : étiquette du nœud
         — node_value : la valeur de l'entrée du dictionnaire (vaut -1 si pas défini).
         — FirstChild : c'est un pointeur vers le premier enfant. Le pointeur est juste un indice dans ces tableaux (vaut -1, si aucun).
         — NextBrother : comme pour firstChild, mais pour les frères du nœud.

     C'est comme une sorte de matrice, ici.

       2. Représentation :

            byte : 1 octet
            char : 2 octets
            int  : 4 octets

        Pour la sauvegarde de l'étiquette, inutile de partir sur des 'char', des bytes suffisent.
        Toutefois, 'byte' est signé, donc on représente [-128, 127]. Mais pour notre cas, ce ne sera pas problématique vu qu'on est sur une représentation ASCII à 1 octet.
        Donc, par exemple, quand pour nous, on parle du byte '129', la vraie valeur sera -127. Mais, on économisera en taille.

        Par contre, pour le reste des tableaux, pas le choix, comme on peut aller jusqu'à 257*n, on doit pouvoir représenter assez de caractères.
        En utilisant des int à 4 octets (32 bits), on peut représenter jusqu'à 8589934591. Donc 257*33423870, soit ~33Mo de fichier texte.

        En tout, on prendra un peu de place en mémoire, mais l'avantage, c'est que ça devrait être statique.

        L'avantage d'utiliser cette technique, au lieu d'utiliser une classe "Node", c'est l'économie de place par nœud.

        Avec une approche naïve, java prendrait déjà 16o, juste pour le header de la classe (sans les arguments de la classe, donc).
        Avec notre approche, chaque nœud prend en tout 13o, ce qui est beaucoup moins.
     */

    private byte[] character;
    private int[] node_value;
    private int[] firstChild;
    private int[] nextBrother;
    private int dict_buff_usage; // Servira de curseur dans le buffer
    private int dict_length; // Servira à donner la taille des nœuds valides du dictionnaire

    private final int VALUE_B;

    private int dict_buff_size; // Taille buffer qui pourra augmenter exponentiellement

    private final int MAX_DICT_SIZE;

    private final int ROOT = 0;

    /**
     * Constructeur de tri
     * @param b Taille 2**b du dictionnaire
     */
    public Trie(int b){

        if(b < 9 || b > 24){
            throw new RuntimeException("Taille de dictionnaire non autorisé ("+b+"). Il doit être compris entre 9 et 24.");
        }

        // Par défaut, on va allouer un buffer de 2^b, qu'on agrandira de manière exponentielle en fonction de la demande.
        int powb = (1 << b); // 2**b, en évitant Math.pow
        powb += 1; // Comme 0 est notre ROOT, on ne le compte pas dans le dictionnaire

        this.VALUE_B = b;

        this.character = new byte[powb];
        this.node_value = new int[powb];
        this.firstChild = new int[powb];
        this.nextBrother = new int[powb];

        // Java rempli de 0, or pour nous -1 est notre null, donc on remplit les tableaux de pointeurs à -1 pour éviter que notre code interprète mal le tableau
        Arrays.fill(this.firstChild, -1);
        Arrays.fill(this.nextBrother, -1);
        Arrays.fill(this.node_value, -1); // Pas spécialement utile à faire ici, mais peut éviter certaines interprétations futures.

        this.dict_buff_usage = 1; // Juste ROOT au départ
        this.dict_length = 0; // Le dictionnaire est vide.
        this.dict_buff_size = powb;

        this.MAX_DICT_SIZE = powb; // Taille max de nœuds dans le dictionnaire
    }

    /**
     * Constructeur de tri, avec taille par défaut : 2**24
     */
    public Trie(){
        this(24); // Par défaut
    }

    /**
     * Initialise les 256 caractères ASCII dans le dictionnaire
     */
    public void initialisation(){
        for(int i = 0; i < 256; i++){
            newNode((byte) i, i, ROOT);
        }
    }

    /**
     * Renvoie true si le dictionnaire est plein (de nœuds valides), false sinon
     */
    public boolean dictionaryIsFull(){
        return dict_length >= MAX_DICT_SIZE;
    }

    /**
     * Renvoie true si le buffer est plein, false sinon
     */
    private boolean bufferIsFull(){
        return dict_buff_usage >= dict_buff_size;
    }

    /**
     * Renvoie la taille du dictionnaire
     */
    public int getLength(){ return dict_length; }

    /**
     * Renvoie la valeur de b initialisée
     */
    public int getVALUE_B(){ return VALUE_B; }

    /**
     * Ajout d'un nœud dans le dictionnaire, ici par défaut, le nœud n'a pas de code.
     * On renvoie l'indice du nouveau nœud ajouté.
     */
    private int newEmptyNode(byte c, int parent){
        this.character[dict_buff_usage] = c;
        this.node_value[dict_buff_usage] = -1;

        // Gestion du cas 1er enfant
        if(this.firstChild[parent] == -1){
            this.firstChild[parent] = dict_buff_usage;
            this.nextBrother[dict_buff_usage] = -1;
        } else {
            int previous_child = this.firstChild[parent];
            this.firstChild[parent] = dict_buff_usage;
            this.nextBrother[dict_buff_usage] = previous_child;
        }

        this.firstChild[dict_buff_usage] = -1;
        dict_buff_usage += 1;

        return dict_buff_usage-1;
    }

    /**
     * Ajout d'un nouveau nœud dans le dictionnaire, avec son code.
     * On renvoie l'indice du nouveau nœud ajouté.
     */
    private int newNode(byte c, int value, int parent){
        this.character[dict_buff_usage] = c;
        this.node_value[dict_buff_usage] = value;

        // Gestion du cas 1er enfant
        if(this.firstChild[parent] == -1){
            this.firstChild[parent] = dict_buff_usage;
            this.nextBrother[dict_buff_usage] = -1;
        } else {
            int previous_child = this.firstChild[parent];
            this.firstChild[parent] = dict_buff_usage;
            this.nextBrother[dict_buff_usage] = previous_child;
        }

        this.firstChild[dict_buff_usage] = -1;
        dict_buff_usage += 1;
        dict_length += 1; //  Cette fois, on ajoute 1, car c'est une nouvelle entrée dans le dictionnaire

        return dict_buff_usage-1;
    }

    /**
     * Ajoute un nouveau nœud dans le dictionnaire s'il n'existe pas, sinon initialise son code.
     * Renvoie une erreur si on essaye de modifier le code d'un nœud déjà initialisé ou que le tableau est plein.
     */
    public void add(byte[] sequence, int value){

        // Vérification de la saisie
        if(sequence.length == 0){
            throw new RuntimeException("La séquence à transmettre ne peut être vide.");
        }

        int index_parent = ROOT; // On commence par le nœud ROOT (ε).

        // On parcourt tout le préfixe d'abord
        for(int i = 0; i < sequence.length - 1; i++){

            byte b = sequence[i];

            int child = findChild(index_parent, b);

            if(child == -1){
                if(dictionaryIsFull()){
                    throw new RuntimeException("Impossible d'ajouter d'autres noeuds. Le dictionnaire est plein.");
                }

                if(bufferIsFull()){
                    growDictBuffer();
                }

                index_parent = newEmptyNode(b, index_parent);
            } else {
                index_parent = child;
            }
        }

        // On s'occupe de la feuille
        byte b = sequence[sequence.length - 1];
        int child = findChild(index_parent, b);

        if(child == -1){
            newNode(b, value, index_parent);
        } else {
            if(node_value[child] == -1){
                node_value[child] = value; // Remodification de la valeur si la feuille n'était pas encore une entrée dans le dictionnaire
                dict_length += 1; // Le nœud devient valide, il augmente de 1.
            } else{
                throw new RuntimeException("Impossible de modifier le code d'une entrée du dictionnaire.");
            }
        }
    }

    /**
     * Renvoie true si le mot est dans le dictionnaire, false sinon
     */
    public boolean wordInDictionary(byte[] mot){
        return getNodeValue(mot) != -1;
    }

    /**
     * Récupère le code dans le dictionnaire, d'un mot passé en paramètre. Ou, renvoie -1 si le mot n'est pas dans le dictionnaire.
     */
    private int getNodeValue(byte[] mot) {

        // Vérification que la saisie est conforme
        if(mot.length == 0){
            return -1;
        }

        int index_parent = ROOT; // On commence par le nœud ROOT (ε).
        int index_current = index_parent;

        for(byte m : mot){

            // Parcours du dictionnaire pour trouver le nœud.
            index_current = findChild(index_parent, m);

            // S'il n'est pas présent, alors on s'arrête : le nœud n'est pas dans le dictionnaire.
            if(index_current == -1){
                return -1;
            }

            index_parent = index_current; // Pour continuer la visite
        }
        return node_value[index_current];
    }

    /**
     * Récupère dans un Match, le code du plus long préfixe ainsi que sa représentation en byte[]
     */
    public Match getLongestPrefix(InputStream in) throws IOException {

        int index_lastCodedNode = -1; // Code du plus long préfixe
        int index_current = ROOT; // On commence par le nœud ROOT (ε).

        int init_buffer_size = 64; // On commence à 64, puis pendant l'itération, il s'adaptera à la demande

        byte[] buffer_prefix = new byte[init_buffer_size];
        int buff_prefix_usage = 0;

        byte[] prefix_saved = new byte[init_buffer_size];
        int prefix_saved_usage = 0;

        // On va enregistrer, poser des flags de taille 1024, et reviendra en arrière s'il dépasse
        // On perdra du temps de calcul sur le coup, mais ça nous permettera d'optimiser au mieux la taille en mémoire du buffer de stream.
        int mark_size = 1024;
        int mark_index_current = index_current;
        int nbRead = 0;

        in.mark(mark_size); // On met un flag juste avant de consommer, pour revenir en arrière à la fin du programme et ne pas consommer le dernier caractère.
        while(true){

            if(nbRead >= mark_size){
                // Reset de notre lecture
                in.reset(); // Retour à la save précédente
                buff_prefix_usage = 0; // "Dépilement" du buffer
                mark_size *= 2; // Augmentation du buffer de lecture
                nbRead = 0; // Remise à 0 du compteur de lecture
                index_current = mark_index_current; // Retour à la save d'index précédente
                in.mark(mark_size); // Redéfinition avec nouveau buffer, sinon on restera coincé
                continue; // On perd la lecture actuelle, mais on lira ensuite avec un buffer 2 fois plus grand.
            }

            int m = in.read(); // ce read fait 1o, donc on 'mark' de 1o (buffer de 1o)
            nbRead += 1;

            // Vérification EOF
            if(m == -1){
                in.reset();
                if (index_lastCodedNode != -1) {
                    return new Match(node_value[index_lastCodedNode], resizeBuffer(prefix_saved, prefix_saved_usage));
                }
                return new Match(-1, resizeBuffer(prefix_saved, 0)); // Sortie vide
            }

            // Vérification présence dans le Trie
            byte character_m = (byte) m; // On le traduit en byte, comme notre programme récupère les étiquettes comme 'byte'
            int index_m = findChild(index_current, character_m);

                // Absent
            if(index_m == -1) {
                in.reset();
                if (index_lastCodedNode != -1) {
                    return new Match(node_value[index_lastCodedNode], resizeBuffer(prefix_saved, prefix_saved_usage));
                }
                return new Match(-1, resizeBuffer(prefix_saved, 0)); // Sortie vide
            }

                // Présent

                    // Nœud pas une entrée du dictionnaire
            if(node_value[index_m] == -1) {

                if(buff_prefix_usage >= buffer_prefix.length){
                    buffer_prefix = Arrays.copyOf(buffer_prefix, 2*buffer_prefix.length); // Utiliser length sera mieux que maintenir un entier buffer_size ici : plus flexible, et éviter les erreurs à gérer trop de variables inutiles
                }

                buffer_prefix[buff_prefix_usage] = character[index_m];
                buff_prefix_usage += 1;

            }
                    // Nœud est une entrée du dictionnaire : on écrit le buffer temporaire dans le buffer définitif
            else {

                if( (buff_prefix_usage + prefix_saved_usage + 1) >= prefix_saved.length ) {
                    prefix_saved = Arrays.copyOf(prefix_saved, 2 * (buff_prefix_usage + prefix_saved_usage) + 1); // Même logique que pour la copie de buffer_prefix, ci-dessus. On augmente la taille du buffer, avec marge de sécurité (+1 pour le nœud courant).
                }

                for(int i = 0; i < buff_prefix_usage; i++){
                    prefix_saved[prefix_saved_usage] = buffer_prefix[i];
                    prefix_saved_usage += 1;
                }

                prefix_saved[prefix_saved_usage] = character[index_m]; // Il ne faut pas oublier le nœud courant, qui est une entrée
                prefix_saved_usage += 1;

                buff_prefix_usage = 0; // Remise à 0 du buffer temporaire (inutile de fill des 0, c'est un tampon).
                index_lastCodedNode = index_m;

                nbRead = 0; // Remise à 0 du compteur de lecture

                mark_index_current = index_m;
                in.mark(mark_size);
            }
            index_current = index_m;
        }
    }

    /*
        Permet de rogner le buffer à la taille nécessaire
     */
    private byte[] resizeBuffer(byte[] buffer, int usage){
        return Arrays.copyOf(buffer, usage);
    }

    /**
     * Augmente la taille des buffers de tri, lorsque c'est trop petit
     */
    private void growDictBuffer(){

        // Garantie que la demande d'agrandissement est réfléchie
        if(!bufferIsFull()){
            throw new RuntimeException("Le buffer est déjà de bonne taille. Inutile d'augmenter plus.");
        }

        int newBuffSize = 2*dict_buff_size;

        byte[] newCharacter  = new byte[newBuffSize];
        int[] newNodeValue   = new int[newBuffSize];
        int[] newFirstChild  = new int[newBuffSize];
        int[] newNextBrother = new int[newBuffSize];

        // Remplir de -1 les tableaux de pointeurs
        Arrays.fill(newFirstChild, -1);
        Arrays.fill(newNextBrother, -1);
        Arrays.fill(newNodeValue, -1); // Idem pour le node_value, pas forcément utile, mais peut éviter des problèmes plus tard

        // Copie intégrale des tableaux
        for(int i = 0; i < dict_buff_usage; i++){
            newCharacter[i] = character[i];
            newNodeValue[i] = node_value[i];
            newFirstChild[i] = firstChild[i];
            newNextBrother[i] = nextBrother[i];
        }

        // On pointe les buffers de trie vers les nouveaux buffers
        character = newCharacter;
        node_value = newNodeValue;
        firstChild = newFirstChild;
        nextBrother = newNextBrother;

        dict_buff_size = newBuffSize;

    }

    // Prends en paramètre l'index du parent et le caractère de l'enfant, recherche dans le dictionnaire et renvoie son index s'il est présent, -1 sinon.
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

}
