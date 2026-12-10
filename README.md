# 🎄 addon-arsenic : pack « Noël »

Pack d'addons de Noël **purement visuels** pour le client [Arsenic](https://github.com/Polycraft1001/arsenic) (Minecraft 1.8.9).
Neige, aurore boréale, traîneau du Père Noël, sapin, bonnet, écharpe… Rien qui aide à jouer, rien qui parle au serveur.

## Les 11 addons

| Addon | Ce qu'il fait |
|---|---|
| **Snowfall** | Des flocons tombent autour de la caméra (densité, vitesse, taille, vent et direction du vent réglables). |
| **Aurora** | Des rubans d'aurore boréale verts et violets ondulent dans le ciel de nuit, derrière le relief, sans éclaircir le monde. |
| **SantaSleigh** | De temps en temps, le traîneau du Père Noël et ses rennes traversent le ciel en laissant une traînée dorée. |
| **GhostTree** | Un sapin décoratif côté client avec boules et guirlande clignotantes, à la position de votre choix. |
| **SantaHat** | Un bonnet de Père Noël (avec pompon) sur votre tête, visible en 3e personne, qui se balance quand vous bougez. |
| **Scarf** | Une écharpe rayée rouge et blanche autour de votre cou, qui flotte derrière vous selon votre vitesse. |
| **SparkleTrail** | Des paillettes dorées (ou neige, festives, arc-en-ciel) derrière vous quand vous sprintez. |
| **Footprints** | Des traces de pas au sol, calculées uniquement à partir de vos positions, qui s'estompent avec le temps. |
| **Companion** | Un petit bonhomme de neige (ou un renne au nez rouge) qui flotte à côté de vous. |
| **CandyCane** | Un sucre d'orge rayé accroché dans votre dos, visible en 3e personne. |
| **SnowBurst** | Une petite gerbe de flocons ou de confettis devant votre caméra quand vous frappez, sans aucun effet sur le combat. |

`NoelLib` est un module caché qui ne fait rien seul : il contient les couleurs, les particules et les fonctions de dessin partagées. Il est activé automatiquement par les addons qui en ont besoin.

## Installation

1. Copiez le dossier `noel/` dans le dossier des packs d'Arsenic : `Arsenic/addons/packs/noel/`
   (`C:\Users\<nom>\Arsenic\addons\packs\noel` sous Windows). Vous pouvez aussi zipper le dossier `noel/` et déposer le `.zip` dans `Arsenic/addons/packs/`.
2. En jeu, tapez `.addon reload`.
3. Ouvrez l'**Addon Manager** (coin en bas à droite de la ClickGUI) : le pack « Noël » apparaît avec ses 11 addons. Activez ceux que vous voulez.

Structure :

```
noel/
├── pack.json
└── impl/
    ├── NoelLib.java
    ├── Snowfall.java      ├── Aurora.java      ├── SantaSleigh.java
    ├── GhostTree.java     ├── SantaHat.java    ├── Scarf.java
    ├── SparkleTrail.java  ├── Footprints.java  ├── Companion.java
    ├── CandyCane.java     └── SnowBurst.java
```

> ⚠️ Ce code n'a pas été compilé ni testé en jeu. Si un fichier ne compile pas, `.addon reload` affiche l'erreur dans le chat : les autres addons se chargent quand même.

## Purement visuel

Tous les addons de ce pack respectent ces règles :

- **Aucune interaction avec le serveur** : pas d'`EventPacket`, aucun paquet envoyé, modifié ou bloqué (y compris `S03` / l'heure du monde), pas de `LagManager`.
- **Aucune aide au jeu** : pas d'`EventSilentRotation`, pas d'`EventMovementInput`, pas de `PlayerUtils.click()`, aucun clic d'inventaire, aucune modification du timing ou de l'animation des coups.
- **Rien sur les autres joueurs ou entités** : tout ce qui est dessiné sur un joueur l'est uniquement sur **vous** (pas de risque d'ESP). `SnowBurst` utilise `EventAttack` seulement pour savoir *quand* vous frappez ; la gerbe apparaît devant votre caméra, jamais sur la cible.
- **Le monde n'est jamais éclairci** : pas de vision de nuit déguisée. L'aurore est dessinée en transparence normale (pas en mode additif), seulement dans le ciel, derrière le relief.
- **Le brouillard n'est pas modifié** : ni sa distance, ni sa densité. Seuls l'aurore et le traîneau, dessinés dans le ciel, désactivent le brouillard le temps de leur propre dessin (comme la vanilla le fait pour les étoiles), puis l'état est restauré.
- **Test de profondeur toujours activé** : rien ne se voit à travers les murs.
- **Aucun élément de HUD.**
- Tous les modules sont en `tier = ModuleTier.QOL` et `category = RENDER` ; la logique (apparition, positions) est dans `EventTick`, le dessin dans `EventRenderWorldLast` ou `EventRenderSky.Post`, et l'état OpenGL modifié est toujours restauré (`glPushAttrib` / `glPopAttrib`).

Joyeux Noël ! 🎅
