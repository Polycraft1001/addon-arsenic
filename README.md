# addon-arsenic

Packs d'addons **purement visuels** pour le client [Arsenic](https://github.com/Polycraft1001/arsenic) (Minecraft 1.8.9).
Rien qui aide à jouer, rien qui parle au serveur.

| Pack | Dossier | Contenu |
|---|---|---|
| 🎄 **Noël** | `noel/` | 11 addons : neige, aurore, traîneau, sapin, bonnet, écharpe… |
| 🌌 **Ciel** | `ciel/` | 8 addons : ciel étoilé et Voie lactée, étoiles filantes, galaxie, comète, trou noir, planète à anneaux, nébuleuse, oiseaux |
| ✨ **Cosmétiques** | `cosmetiques/` | 1 addon : cape en particules |

Chaque pack est indépendant : vous pouvez installer seulement ceux que vous voulez.

## 🎄 Pack « Noël »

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

`NoelLib` est un module caché qui ne fait rien seul : il contient les couleurs, les particules et les fonctions de dessin partagées du pack.

## 🌌 Pack « Ciel »

| Addon | Ce qu'il fait |
|---|---|
| **StarField** | Jusqu'à 4000 étoiles de tailles et de couleurs variées (blanches, bleues, jaunes, orangées) qui scintillent, quelques étoiles très brillantes avec des éclats en croix, et une Voie lactée (nuages doux + bandes de poussière sombres). Le tout tourne avec le ciel comme les étoiles vanilla. |
| **ShootingStars** | Des étoiles filantes avec une traînée dégradée et des étincelles, de rares bolides colorés (vert, orange, violet), et un bouton « Pluie de météores » : pendant 20 s, des dizaines d'étoiles filantes partent d'un même point du ciel. |
| **Galaxy** | Une immense galaxie spirale (bulbe lumineux, bras faits de milliers d'étoiles, halo, petites nébuleuses roses) qui tourne lentement. Taille, position, inclinaison, orientation, nombre de bras et couleurs réglables. |
| **Comet** | Une grande comète : noyau, chevelure, queue d'ions bleue avec des filaments et queue de poussière dorée courbée. Les queues pointent toujours à l'opposé du soleil. |
| **BlackHole** | Un trou noir façon *Interstellar* : ombre noire, anneau de photons, disque d'accrétion qui tourne (plus brillant du côté qui vient vers vous) et halo de lumière déviée au-dessus et en dessous. |
| **Planets** | Une planète à anneaux (taille, position, couleur, ouverture et rotation des anneaux réglables) et deux petites lunes qui tournent lentement autour. |
| **Nebula** | Des nuages de nébuleuse à deux couleurs, très peu opaques, avec une lente dérive. La « graine » change leur disposition. |
| **BirdFlock** | De temps en temps, une volée d'oiseaux en V traverse le ciel de jour en battant des ailes (bouton « Lancer une volée » pour en voir une tout de suite). |

`SkyLib` est le module caché qui contient les outils partagés du pack. Comme pour le ciel vanilla, ces effets ne s'affichent qu'avec une distance de rendu d'au moins 4 chunks.

💡 Combo conseillé pour un ciel de nuit spectaculaire : **StarField** + **Galaxy** + **ShootingStars** (+ **Aurora** du pack Noël).

## ✨ Pack « Cosmétiques »

| Addon | Ce qu'il fait |
|---|---|
| **ParticleCape** | Une cape faite de particules, accrochée à vos épaules, qui se soulève et ondule quand vous courez et laisse une traîne. Palettes : Dégradé (2 couleurs au choix), Galaxie, Feu, Glace, Arc-en-ciel. Visible en 3e personne. |

## Installation

1. Copiez le ou les dossiers voulus (`noel/`, `ciel/`, `cosmetiques/`) dans le dossier des packs d'Arsenic : `Arsenic/addons/packs/`
   (`C:\Users\<nom>\Arsenic\addons\packs\` sous Windows). Vous pouvez aussi zipper un dossier et déposer le `.zip` dans `Arsenic/addons/packs/`.
2. En jeu, tapez `.addon reload`.
3. Ouvrez l'**Addon Manager** (coin en bas à droite de la ClickGUI) et activez les addons voulus. Les modules cachés (`NoelLib`, `SkyLib`) sont activés automatiquement par les addons qui en ont besoin.

Structure :

```
addon-arsenic/
├── noel/
│   ├── pack.json
│   └── impl/  NoelLib, Snowfall, Aurora, SantaSleigh, GhostTree, SantaHat,
│              Scarf, SparkleTrail, Footprints, Companion, CandyCane, SnowBurst (.java)
├── ciel/
│   ├── pack.json
│   └── impl/  SkyLib, StarField, ShootingStars, Galaxy, Comet, BlackHole,
│              Planets, Nebula, BirdFlock (.java)
└── cosmetiques/
    ├── pack.json
    └── impl/  ParticleCape.java
```

> ⚠️ Ce code n'a pas été compilé ni testé en jeu. Si un fichier ne compile pas, `.addon reload` affiche l'erreur dans le chat : les autres addons se chargent quand même.

## Purement visuel

Tous les addons de ce dépôt respectent ces règles :

- **Aucune interaction avec le serveur** : pas d'`EventPacket`, aucun paquet envoyé, modifié ou bloqué (y compris `S03` / l'heure du monde), pas de `LagManager`.
- **Aucune aide au jeu** : pas d'`EventSilentRotation`, pas d'`EventMovementInput`, pas de `PlayerUtils.click()`, aucun clic d'inventaire, aucune modification du timing ou de l'animation des coups.
- **Rien sur les autres joueurs ou entités** : tout ce qui est dessiné sur un joueur l'est uniquement sur **vous** (pas de risque d'ESP). `SnowBurst` utilise `EventAttack` seulement pour savoir *quand* vous frappez ; la gerbe apparaît devant votre caméra, jamais sur la cible.
- **Le monde n'est jamais éclairci** : pas de vision de nuit déguisée. Les effets de ciel (étoiles, galaxie, comète, trou noir, aurore, planète, nébuleuse) utilisent une transparence normale (jamais additive), une opacité limitée, et sont dessinés derrière le relief.
- **Le brouillard n'est pas modifié** : ni sa distance, ni sa densité. Les effets dessinés dans le ciel désactivent seulement le brouillard le temps de leur propre dessin (comme la vanilla le fait pour les étoiles), puis l'état est restauré.
- **Test de profondeur toujours activé** : rien ne se voit à travers les murs.
- **Aucun élément de HUD.**
- Tous les modules sont en `tier = ModuleTier.QOL` et `category = RENDER` ; la logique (apparition, positions) est dans `EventTick`, le dessin dans `EventRenderWorldLast` ou `EventRenderSky.Post`, et l'état OpenGL modifié est toujours restauré (`glPushAttrib` / `glPopAttrib`).
