package delaterrealassiette;

/**
 * Ennemi qui patrouille et blesse le joueur au contact.
 *
 * Comportement : le monstre avance dans sa direction et fait demi-tour
 * lorsqu'il heurte un mur ou lorsqu'il arrive au bord d'un vide trop profond
 * (plus de CHUTE_MAX pixels). Il ne saute pas ; la gravité et les collisions
 * sont celles d'Entite.
 *
 * Après avoir touché le joueur, il attend delaiEntreDegats ticks avant de
 * pouvoir le blesser à nouveau, pour éviter de vider la vie en un instant.
 *
 * Les différents monstres sont des Monstre paramétrés (vitesse, dégâts,
 * hitbox, sprite) créés par des méthodes de fabrique comme creerRat().
 */
public class Monstre extends Entite {
    private static final int delaiEntreDegats = 25;
    /** Hauteur de chute maximale que le monstre accepte avant de faire demi-tour. */
    private static final int CHUTE_MAX = 96;
    private final int vitesse;
    private final int degats;
    private int delaiAvantDegats;
    
    private final boolean vole;
    private static final int DISTANCE_VOL = 320;  // pixels parcourus avant de faire demi-tour
    private static final int PAUSE_VOL = 50;      // tics d'attente à chaque bout
    private int distanceParcourue;
    private int pauseRestante;
    
    private static final int PAUSE_SAUT = 20;   // tics d'attente au sol entre deux bonds
    private final int forceSaut;
    private int pauseSaut;

    /**
     * @param vitesse pixels parcourus par tick
     * @param degats points de vie retirés au joueur à chaque contact
     * @param hitbox {largeur, hauteur} en pixels
     */
    
    public Monstre(Map map, int positionX, int positionY, int vitesse, int degats,
        int[] hitbox, String cheminImage, boolean vole) {
    this(map, positionX, positionY, vitesse, degats, hitbox, cheminImage, vole, 0);
    }
    
   
    public Monstre(Map map, int positionX, int positionY, int vitesse, int degats,
            int[] hitbox, String cheminImage, boolean vole, int forceSaut) {
        super(map, positionX, positionY);
        this.vitesse = vitesse;
        this.degats = degats;
        this.hitbox = hitbox;
        this.cheminImage = cheminImage;
        this.vole = vole;
        this.forceSaut = forceSaut;
        chargerImage(cheminImage);
    }

    @Override
    public int getVitesse() {
        return vitesse;
    }

    /** Les monstres ne sautent pas. */
    @Override
    public int getForceSaut() {
        return forceSaut;
    }

    /**
     * Sonde verticalement sous la colonne x pour savoir s'il y a un sol à
     * moins de CHUTE_MAX pixels.
     */
    private boolean solAtteignable(int positionX) {
        int yLimite = Math.max(0, positionY - 1 - CHUTE_MAX);
        for (int y = positionY - 1; y >= yLimite; y--) {
            if (map.collisionHitbox(positionX, y, 1, 1)) {
                return true;
            }
        }
        return false;
    }
    
    /* ________________________________________________________________
 * ACTION : Vole sans gravité : patrouille en vague.
 * ________________________________________________________________ */
    private void voler() {
        vitesseX = 0;
        vitesseY = 0;                                   // altitude constante, jamais de gravité

        if (pauseRestante > 0) {
            pauseRestante--;                            // attend à un bout du trajet
        } else {
            int sens = isRegardeVersLaGauche() ? -1 : 1;
            int xMax = map.getLargeurPixels() - hitbox[0];

        // déplacement direct : volontairement sans collision avec les tuiles
            positionX = Math.max(0, Math.min(xMax, positionX + sens * vitesse));
            distanceParcourue += vitesse;

            boolean auBord = positionX == 0 || positionX == xMax;
            if (auBord || distanceParcourue >= DISTANCE_VOL) {
                definirOrientationGauche(!isRegardeVersLaGauche());
                distanceParcourue = 0;
                pauseRestante = PAUSE_VOL;
            }
        }

        if (delaiAvantDegats > 0) {
            delaiAvantDegats--;
        }
    }
    
    
    /* ACTION : Avance par bonds : attend au sol, saute dans sa direction,
 *          et fait demi-tour dès qu'un mur le bloque ou qu'un trou
 *          l'attend à l'atterrissage. */
    private void sauter() {
        boolean auSol = estAuSol();

        if (auSol && pauseSaut > 0) {
            pauseSaut--;                       // immobile entre deux bonds
            vitesseX = 0;
            vitesseY = 0;
        } else {
            if (auSol) {
            // portée approximative d'un bond : vitesse x ~7 tics de vol
                int portee = vitesse * 7;
                int sens = isRegardeVersLaGauche() ? -1 : 1;
                int xAtterrissage = sens > 0
                        ? positionX + hitbox[0] - 1 + portee : positionX - portee;
                if (!solAtteignable(xAtterrissage)) {
                    definirOrientationGauche(sens > 0);   // trou devant : demi-tour
                }
                vitesseY = forceSaut;                     // décollage
                pauseSaut = PAUSE_SAUT;
            } else {
                vitesseY = Math.max(vitesseY + gravite, vitesseYMin);
            }

            vitesseX = (isRegardeVersLaGauche() ? -1 : 1) * vitesse;
            deplacer();

            if (vitesseX == 0) {               // mur touché en plein bond
                definirOrientationGauche(!isRegardeVersLaGauche());
            }
        }

        if (delaiAvantDegats > 0) {
            delaiAvantDegats--;
        }
    }


    /**
     * Tick de patrouille : regarde le bord avant, fait demi-tour devant un
     * vide (sauf s'il y a une échelle), applique la gravité puis se déplace.
     * Si le déplacement a été bloqué (vitesseX remise à 0 par un mur), le
     * monstre se retourne. L'orientation du sprite sert aussi de direction.
     */
    @Override
    public void mettreAJour() {
        if (forceSaut > 0) {
        sauter();
        return;
        }
        
        if (vole) {
        voler();
        return;
        }

        int direction = isRegardeVersLaGauche() ? -1 : 1;
        boolean estAuSol = estAuSol();
        int xAvant = direction > 0
                ? positionX + hitbox[0] - 1 + vitesse : positionX - vitesse;

        boolean echelleDevant = map.chevaucheEchelle(xAvant, positionY,
                hitbox[0], hitbox[1]);
        if (estAuSol && !echelleDevant && !solAtteignable(xAvant)) {
            definirOrientationGauche(direction > 0);
            direction = -direction;
        }

        vitesseX = direction * vitesse;
        if (estAuSol) {
            vitesseY = 0;
        } else {
            vitesseY = Math.max(vitesseY + gravite, vitesseYMin);
        }

        deplacer();
        if (vitesseX == 0) {
            definirOrientationGauche(!isRegardeVersLaGauche());
        }
        if (delaiAvantDegats > 0) {
            delaiAvantDegats--;
        }
    }

    /** Blesse le joueur s'il touche le monstre et que le délai entre deux coups est écoulé. */
    public void infligerDegatsAuContact(Joueur joueur) {
        if (delaiAvantDegats == 0 && enCollisionAvec(joueur)) {
            joueur.modifierPointsDeVie(-degats);
            delaiAvantDegats = delaiEntreDegats;
        }
    }

    /**
     * Fabrique du rat : lent (2 px/tick), 8 dégâts par contact.
     *
     * @param positionX position en pixels (déjà convertie depuis les tuiles par Map)
     */
    public static Monstre creerRat(Map carte, int positionX, int positionY) {
        return new Monstre(carte, positionX, positionY, 3, 15,
                new int[]{21, 17}, "images/sprites/Rat_v1.png", false);
    }
    
    public static Monstre creerPigeon(Map carte, int positionX, int positionY) {
        return new Monstre(carte, positionX, positionY, 6, 12,
            new int[]{14, 12}, "images/sprites/pigeon.png", true);
}
    
    public static Monstre creerCriquet(Map carte, int positionX, int positionY) {
    return new Monstre(carte, positionX, positionY, 4, 20,
            new int[]{23, 16}, "images/sprites/criquet.png", false, 12);
    }
    
    
}
