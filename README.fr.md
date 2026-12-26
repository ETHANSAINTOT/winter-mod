# Mountain 5.1

*English version: [README.md](README.md)*

Un monde de montagne entier pour Minecraft Java 26.4.1 (NeoForge), du fond marin à −128 m jusqu’aux sommets à 5 550 m. Un bloc vaut un mètre. Des stations, dix-huit sortes de remontées à construire soi-même, une météo réglable zone par zone, une neige qui change, et une vingtaine de sports.

Le mod est en anglais ; si ton jeu est réglé en français, tout passe en français, pancartes et panneaux compris.

## Installer

Dans le dossier `mods` d’une instance **NeoForge 26.4.1** (client, et serveur en réseau), mets un seul fichier :

- `out/mountain-neoforge-26.4.1-5.1.0.jar`

Il faut **NeoForge 26.4.1.5-beta ou plus récent**, et aucun autre mod : ni MTR, ni API.

**Commence un nouveau monde.** La 5.1 redessine les stations et leurs remontées : dans un monde de la 5.0, les zones déjà visitées ne se raccorderont pas aux nouvelles. Un monde de la 4.0 ne s’ouvrira pas correctement. À la première réouverture d’un monde, le jeu avertit que la dimension est « expérimentale » ; c’est normal, et il ne le redit plus.

## Démarrer

1. Fabrique un **Forfait montagne**. Clic droit : tu arrives au village de la première station, sur un plateau à environ 1 500 m quelle que soit la graine. Nouveau clic droit depuis là-haut : retour. Maj + clic droit : choisir une autre station.
2. **Clic droit au sol** pour poser ton matériel, **clic droit dessus** pour monter, **Maj** pour descendre. Maj + clic droit le range.
3. Tout utilise tes touches habituelles : déplacement, saut et sprint.

Un **livret** t’est donné à ta première connexion. Il explique tout le mod, en français et en anglais (bouton en haut à droite), et dessine toutes les recettes.

`/logbook` affiche tes points par sport et ton niveau. Chaque niveau rapporte des émeraudes.

## Le monde

La graine décide de tout : côtes, chaînes, îles, biomes, stations et pistes.

| Altitude | Ce qu’on y trouve |
| --- | --- |
| 5 751 et plus | Construction impossible : la limite est **y = 5750** |
| 5 550 | Le Toit du Monde, plus haut sommet |
| 3 500 | Au-dessus, il faut un masque à oxygène |
| ~1 500 | Le plateau d’arrivée |
| 0 | Niveau de la mer : plages, falaises, îles |
| −128 | Fond marin |

L’essentiel des terres forme un continent très haut. Les îles sont des montagnes posées sur l’eau.

### Neige et saisons

| Altitude | Neige |
| --- | --- |
| Sous 1 200 | Jamais |
| 1 200 à 3 200 | Selon la région : pays d’hiver, pays d’été, et entre les deux une fonte de printemps par plaques |
| Au-dessus de 3 200 | Toujours, sauf sur les parois rocheuses |

Une région garde sa saison sur des milliers de blocs. Une station de ski et une station d’été ne sont jamais voisines : sur les mondes mesurés, les plus proches sont à près de deux kilomètres l’une de l’autre.

Il y a 66 biomes : mélèzes, landes à myrtilles, plateaux de lavande, lacs gelés, châtaigneraies, vignes, désert de sel, pénitents de neige, piliers de pierre, montagnes arc-en-ciel, volcan, plages, falaises… Les structures de l’overworld n’apparaissent plus ; les bâtiments d’ici n’existent qu’ici, comme les monastères, phares, châteaux, camps de base, hôtels de sel ou passerelles dans les arbres.

## Trouver un lieu

| Commande | Effet |
| --- | --- |
| `/mountain around` | Les stations et le géant autour de toi |
| `/mountain locate <lieu>` | Le lieu le plus proche, cliquable pour s’y rendre : `canyon`, `ski_jump`, `village`, `monastery`… |
| `/mountain lifts` | Les remontées de la station, leur état et leurs coordonnées |
| `/mountain map` | Imprime le plan de la station |
| `/locate structure mountain:<lieu>` | La commande normale connaît les mêmes lieux |
| `/locate biome mountain:<biome>` | Fonctionne à toute altitude |

**Plan du domaine.** Un clic droit affiche la station autour de toi : pistes, remontées, canyons, sentiers et villages. Depuis cet écran, tu l’imprimes sur une carte, ou en affiche de neuf cartes à accrocher dans des cadres, feuille A1 en haut à gauche.

## Remontées

### La construire avec le kit

Le **Kit de remontée** construit tout seul gares, pylônes, câble et véhicules, en montagne comme dans l’overworld.

1. **Clic dans le vide** : choisis la famille, le modèle, les places et la couleur.
2. **Clic au sol** : la première gare.
3. **Clic au sol plus loin** : la seconde gare. Le tracé s’affiche avant de construire.

| Famille | Places | Pour quoi faire |
| --- | --- | --- |
| Tapis | — | Débuter, sur une pente douce |
| Téléski (tire-fesses) | 1 ou 2 | Le moins cher ; la piste de montée est aplanie toute seule |
| Télésiège | 2 à 10 | La remontée passe-partout |
| Télécabine | 4 à 16 | À l’abri, sur de longues lignes |
| Téléphérique | 20 à 200 | Une ou deux très grandes cabines, pour monter très haut ou changer de vallée |

Si le tracé est refusé, le message dit pourquoi. **Clic droit sur une grande roue ou sur le pupitre** pour régler la remontée ou la démonter : le terrain redevient comme avant. Si le jeu se ferme pendant le chantier, le terrain est remis en état et le kit rendu.

### La construire pièce par pièce

1. Pose une **Poulie motrice** à chaque bout, sur la structure de ton choix : le mod n’impose aucun bâtiment.
2. Pose des **Têtes de pylône** entre les deux, au sommet de n’importe quel pilier : le **Tube de pylône** monte aussi haut que tu veux. La **Tête de pylône en compression** retient le câble par le dessus, dans un creux. 96 appuis au plus.
3. Pour une **gare intermédiaire**, pose des **Roues de guidage** à la place d’une tête. On peut y monter, en descendre, et la ligne peut y changer de direction.
4. Avec le **Câble porteur**, clique la première poulie, chaque appui, puis la dernière poulie. La remontée démarre aussitôt.
5. **Clic droit sur une poulie** pour la régler. La page *Véhicules* choisit la sorte, les places, la couleur, les portes, l’espacement et la vitesse ; la page *Exploitation* règle l’ouverture, les horaires, le ralenti, la limite de vent, le forfait exigé et le garage.
6. Mets de la neige au sol dans les gares de télésiège et de téléski : on y arrive et on en repart skis aux pieds.

Seuls la personne qui a posé la remontée, son équipe et les opérateurs peuvent en changer les réglages.

| Sorte | Places | Portée entre deux appuis | Vent limite |
| --- | --- | --- | --- |
| Téléski à corde | 1 | 60 m | 90 km/h |
| Téléski à perches, débrayable, à enrouleur | 1 | 120 m | 85 km/h |
| Téléski à archets | 2 | 120 m | 85 km/h |
| Tapis roulant | — | 96 m | 120 km/h |
| Télésiège à pince fixe | 1 à 4 | 300 m | 65 km/h |
| Télésiège débrayable | 2 à 10 | 300 m | 60 km/h |
| Télémix (sièges et cabines) | 4 à 10 | 300 m | 60 km/h |
| Télécabine | 4 à 16 | 350 m | 70 km/h |
| Télécabine pulsée | 4 à 10 | 300 m | 65 km/h |
| Funitel | 16 à 30 | 500 m | 110 km/h |
| Télécabine 2S | 10 à 20 | 800 m | 80 km/h |
| Télécabine 3S | 20 à 38 | 1 500 m | 108 km/h |
| Téléphérique | 20 à 200 | 1 500 m | 80 km/h |
| Funiculaire | 40 à 200 | 64 m, au sol | 150 km/h |
| Ascenseur incliné | 6 à 24 | 64 m, au sol | 150 km/h |
| Train à crémaillère | 40 à 160 | 64 m, au sol | 130 km/h |

### Monter et descendre

- **Télésiège, téléski, tapis** : garde tes skis, avance sur le **Tapis d’embarquement**, le siège te prend.
- **Cabine** : entre en marchant par les portes ouvertes, ou clique le portillon. Tes skis se rangent quand ta place est sûre, et tu descends du côté des portes.
- **Portillon** : il te donne un numéro dans la file, par gare et par sens.
- **Maj** pour sauter. Au-dessus du vide, une protection évite la chute mortelle.
- Un obstacle sur la ligne ou un signal de redstone sur une poulie **arrête la remontée**.

### Forfaits, pannes et entretien

Deux options du serveur, éteintes au départ :

- `passes` : les portillons demandent un **Forfait**, à acheter en émeraudes à une **Borne de forfaits** (journée, semaine, saison, piéton, débutant, multi-stations).
- `breakdowns` : usure, givre, coupures de courant. Répare avec la **Caisse à outils des remontées** et des pépites de fer, en cliquant sur une gare. Le moteur de secours ramène les passagers.

### Pour Minecraft Transit Railway

Le mod n’utilise plus MTR. Les véhicules créés pour lui sont dans un pack de ressources à part : `out/mountain-mtr-cable-cars-5.1.0.zip`.

Il se place dans le dossier `resourcepacks` d’un jeu **1.20.4 avec MTR 4**, sans ce mod. 72 véhicules s’ajoutent à la liste **cable car** du dépôt :

- Télésièges de 2, 4, 6, 8 ou 10 places. Si les sièges partent en arrière sur ta ligne, prends le modèle *retourné*.
- Télécabines de 4, 6, 8, 10 ou 12 places, portes à gauche, à droite ou des deux côtés.
- Téléphériques à étage de 80 ou 120 places. La cabine pend environ 8 blocs sous le câble : relève la ligne ou creuse le quai.

## Stations

Les villages se trouvent entre 1 200 et 3 800 m, la moitié autour de 2 150 m.

| Station | Saison | Caractère |
| --- | --- | --- |
| Débutants | Hiver | Jardin des neiges, tapis, fil neige, mini-snowpark et pentes très douces |
| Familiale | Hiver | Pentes douces, luge, mini-park |
| Nordique | Hiver | Tremplins, boucles de fond, motoneiges |
| Station de ski | Hiver | La plus complète : pistes de toutes les couleurs, slaloms, tremplin |
| Freestyle | Hiver | Snowparks, half-pipes, big air, ski cross |
| Freeride | Hiver | Pistes noires, faces et couloirs |
| Glaciaire | Hiver | Plus de 1 000 m de dénivelé, téléphérique, super-G, kilomètre lancé |
| Station d’été | Été | Téléphérique panoramique, sentiers, falaises, VTT, canyon et rafting |
| Bike park | Été | Neuf pistes de VTT, de la verte à la noire |
| Massif des eaux vives | Été | Canyons, rivières, falaises et sentiers |
| Géant | Les deux | Une montagne immense, avec camps et refuges jusqu’au sommet |

Pistes, canyons, rivières et sentiers mènent toujours quelque part : un village, une remontée, ou une sortie par un chemin ou une échelle. Stades, luges, tyroliennes et falaises ont une remontée ou un chemin pour y monter, et une piste ou un chemin qui redescend au village : suis les panneaux « Accès ».

**Slalom.** Piquets rouges par la droite, bleus par la gauche. L’épaule peut les toucher. Une porte manquée coûte 2 secondes.

**Compétitions.** Le **Tableau des compétitions** lance slalom, géant, super-G, descente, cross, half-pipe, slopestyle, big air, saut, kilomètre lancé, biathlon, luge, VTT ou freeride noté. Ton meilleur passage redescend à côté de toi, et le classement garde les records.

**Luge sur rails.** Une station sur rails attend dans la plupart des stations de ski : clique le guichet, avance pour accélérer, recule pour freiner.

**VTT.** Pose ton vélo en haut d’une piste de terre : virages relevés, sauts et bosses jusqu’au village. Le loueur est au pied des remontées.

**Tyrolienne.** Clique la borne de la plateforme, en haut. Sprint pour te grouper, recule pour freiner. On la trouve dans les stations d’été, et dans certaines stations de ski.

**Biathlon.** Skie jusqu’au pas de tir, reste immobile un instant, puis tire sur les cibles.

## Météo et neige

Le monde est découpé en zones : une autour de chaque station, et des carrés de 1 024 blocs ailleurs. Chaque zone a son propre temps, qui se fond dans celui de la voisine. Quatorze temps se succèdent, de la mer de nuages au blizzard.

**Tablette météo.** Clic droit : tu vois le temps et les prévisions de ta zone, et tu les changes. Choisis un ciel, ajuste pluie, orage, vent, direction, rafales, température, brouillard et mer de nuages, puis la durée. Tout le monde peut s’en servir ; `sharedWeather: false` la réserve aux opérateurs. Elle marche aussi dans l’overworld, où un ciel de neige fait vraiment neiger et geler, même en plaine.

Le vent ferme les remontées, chacune à sa limite. La neige se tasse sous les passages, devient dure, glacée, lourde ou en bosses, et les stations dament la nuit. Hors piste, une pente raide et chargée peut partir : lis le **bulletin** avant.

| Commande | Effet |
| --- | --- |
| `/mountain bulletin` | Temps, vent, neige fraîche et danger d’avalanche |
| `/mountain snow` | L’état de la neige sous tes pieds |
| `/mountain weather <temps>` ou `auto` | Imposer un temps partout, ou rendre la main au mod et effacer les réglages des tablettes (opérateurs) |

**Secours.** Prends un **détecteur**, une **sonde** et une **pelle** pour chercher quelqu’un sous la neige. Le **Téléphone de montagne** appelle les pisteurs, et montre plan, remontées, pistes, itinéraire, météo, webcams et amis. La **Charge de déclenchement** et l’**Exploseur** font partir une pente avant les skieurs.

## Commandes de pilotage

| Matériel | Avancer / reculer | Gauche / droite | Saut | Sprint |
| --- | --- | --- | --- | --- |
| Skis, snowboard | pousser / freiner | tourner | maintenir puis relâcher | recherche de vitesse |
| — en l’air | saltos | rotations | maintenir pour attraper | |
| Motoneige | gaz / frein | tourner | petit saut | |
| Luge | pousser / freiner | tourner | petit saut | position couchée |
| Dameuse | avancer / reculer | tourner | fraise | lame |
| Chasse-neige | avancer / reculer | tourner | étrave | |
| Quad, navette, camion | gaz / frein | tourner | | |
| VTT | pédaler / freiner | tourner | sauter | |
| Hélicoptère | avancer / reculer | tourner | monter | descendre |
| Raft (jusqu’à 4) | pagayer / retenir | tourner | | |
| Parapente | accélérateur / freins | virer | | spirale |
| Wingsuit | piquer ou planer avec le regard | tourner | ouvrir le parachute | |
| Escalade | prise suivante | prise suivante | maintenir, relâcher **dans le vert** : jeté | |
| Rappel | remonter / descendre | se balancer | bondir de la paroi | |

Les engins roulent au carburant : clique dessus avec un **Jerrican** ou du charbon.

Les canyons demandent un baudrier pour les rappels : clic droit sur le relais. Pour grimper, clic droit sur l’assureur automatique au pied d’une voie ; les prises d’une même couleur forment la voie.

## Créer un parcours

Pose un départ, des portes et une arrivée. Avec le **traceur**, clique-les dans l’ordre (64 portes au plus). Pour un panneau de piste, tiens un panneau de direction ou une pancarte en sapin et tape `/piste red 12 Les Chamois`.

## Dans l’overworld

| Élément | Comment |
| --- | --- |
| Remontée | Le kit, deux clics au sol |
| Neige | La tablette météo, les canons et perches à neige quand il fait froid |
| Piste | Neige damée, balises, filets, panneaux, portes, rails, départ et arrivée ; la dameuse travaille aussi |
| Bâtiments | `/mountain build <bâtiment>` devant toi, `/mountain build undo` pour enlever le dernier (opérateurs) : `chalet`, `hut`, `chapel`, `igloo`, `castle`, `garage`, `helipad`… |
| Sports et engins | Skis, luge, motoneige, parapente, wingsuit, VTT, escalade avec prises et assureur |

Restent propres à la montagne : avalanches, neige qui se transforme, compétitions des stations, luge sur rails et tyroliennes.

## Réglages et performances

| Fichier | Contenu |
| --- | --- |
| `config/mountain-server.json` | Météo (dont `sharedWeather`), livret au départ (`guideAtStart`), neige vivante, damage, avalanches, fatigue, fixations, forfaits, pannes, carburant, droits sur les remontées |
| `config/mountain-client.json` | Distances d’affichage, balancement, brouillard, particules, fantômes, graphismes allégés |

| Commande | Effet |
| --- | --- |
| `/mountainview modest` | Graphismes allégés, pour les petites machines |
| `/mountainview performance` | Temps de dessin du mod sur ton ordinateur |
| `/mountainview reload` | Relit les réglages du client |
| `/mountain performance` | Temps de génération, de lumière et d’écriture sur le serveur |
| `/mountain pregen resort` ou `radius <chunks>` | Prépare le terrain à l’avance ; `pause`, `resume`, `status` |
| `/mountain reload` | Relit les réglages du serveur |
| `/mountain inspect` | Cherche les blocs qui gênent les remontées alentour |
| `/mountain building <sorte>` | Trouve un bâtiment ou un équipement précis |

## Limites

- Pour dépasser y = 2031, le mod réorganise le codage des positions. En échange, **tous les mondes** sont limités à ±16,7 millions de blocs en X et Z au lieu de ±30 millions.
- Un monde créé avec ce mod doit être ouvert avec ce mod.
- Le premier chargement d’une zone neuve prend quelques secondes. `/mountain pregen` le fait à l’avance.
- **Compatibilité** : la 5.1 n’a été essayée que seule, avec NeoForge. Les mods de rendu et d’optimisation ne sont pas testés. La dimension fait 5 888 blocs de haut : Distant Horizons risque de ne pas l’afficher.

## Compiler

`docker compose up --build` produit le JAR et le pack MTR dans `out`. Avec Java 25 sur la machine, `./gradlew build` fait la même chose.

## Recettes

`/` sépare les lignes et `·` est une case vide.

- **Kit de remontée** × 1 — `CIC / IRI / PPP` où C = `iron_chain`, I = `iron_block`, R = `redstone_block`, P = `#planks`
- **Tablette météo** × 1 — `CGC / GRG / CGC` où C = `copper_ingot`, G = `glass_pane`, R = `redstone`
- **Livret de Mountain** × 1 — `book`, `snowball`
- **Accélérateur** × 1 — `powered_rail`, `snowball`, `redstone`
- **Altimètre et guide des Alpes** × 1 — `compass`, `copper_ingot`, `glass`
- **Anémomètre** × 1 — `W·W / ·R· / ·I·` où W = `white_dye`, R = `redstone`, I = `iron_ingot`
- **Armoire électrique** × 1 — `IRI / ICI / IRI` où I = `iron_ingot`, R = `redstone`, C = `comparator`
- **Assureur automatique** × 1 — `iron_ingot`, `redstone`, `string`, `string`
- **Atelier de panneaux** × 1 — `crafting_table`, `spruce_sign`, `ink_sac`
- **Baggy** × 1 — `XYX / X·X / X·X` où X = `#wool`, Y = `leather`
- **Balcon savoyard** × 6 — `LLL / PPP / P·P` où L = `stripped_spruce_log`, P = `spruce_planks`
- **Balise de nuit** × 1 — `lantern`, `copper_ingot`, `snowball`
- **Balise de piste** × 4 — `stick`, `stick`, `white_dye`, `blue_dye`
- **Balise lumineuse** × 2 — `O / G / I` où O = `orange_dye`, G = `glowstone_dust`, I = `iron_ingot`
- **Banc de montagne** × 2 — `··P / PPP / S·S` où P = `spruce_planks`, S = `stick`
- **Bardage de chalet** × 12 — `SSS / PPP` où S = `stripped_spruce_log`, P = `spruce_planks`
- **Barrière de file** × 6 — `IRI / I·I` où I = `iron_ingot`, R = `red_wool`
- **Barrière de slalom** × 4 — `spruce_fence`, `red_dye`, `snowball`
- **Baudrier et corde** × 1 — `string`, `string`, `string`, `iron_ingot`, `leather`
- **Bonnet à pompon** × 1 — `XYX / X·X` où X = `#wool`, Y = `leather`
- **Boots de snowboard** × 1 — `X·X / XYX` où X = `#wool`, Y = `leather`
- **Borne de distance** × 4 — `WB / I·` où W = `white_dye`, B = `blue_dye`, I = `iron_ingot`
- **Borne de forfaits** × 1 — `III / GRG / IPI` où I = `iron_ingot`, G = `glass_pane`, R = `redstone`, P = `paper`
- **Borne de la luge** × 1 — `ISI / ·R· / ·I·` où I = `iron_ingot`, S = `glass_pane`, R = `redstone`
- **Borne d’information** × 1 — `copper_ingot`, `redstone`, `compass`
- **Brasero** × 1 — `ICI / ·I·` où I = `iron_ingot`, C = `campfire`
- **Câble porteur** × 1 — `CCC / CSC / CCC` où C = `iron_chain`, S = `slime_ball`
- **Caisse à outils des remontées** × 1 — `N·N / IRI / III` où N = `iron_nugget`, I = `iron_ingot`, R = `red_dye`
- **Camion de maintenance** × 1 — `YCG / III / M·M` où Y = `yellow_dye`, C = `chest`, G = `glass_pane`, I = `iron_block`, M = `minecart`
- **Canon à neige** × 1 — `IFI / IBI / RIR` où I = `iron_ingot`, F = `snow_block`, B = `water_bucket`, R = `redstone`
- **Carabine de biathlon** × 1 — `··I / ·IP / P··` où I = `iron_ingot`, P = `spruce_planks`
- **Casier à skis** × 4 — `III / ICI / III` où I = `iron_ingot`, C = `ender_chest`
- **Casque d’eaux vives** × 1 — `XYX / X·X` où X = `dried_kelp`, Y = `slime_ball`
- **Casque et frontale** × 1 — `XYX / X·X` où X = `leather`, Y = `iron_ingot`
- **Casque et masque de ski** × 1 — `XYX / X·X` où X = `leather`, Y = `blue_wool`
- **Charge de déclenchement** × 2 — `S· / TR` où S = `string`, T = `tnt`, R = `red_dye`
- **Chasse-neige** × 1 — `ODG / III / M·M` où O = `orange_dye`, D = `iron_door`, G = `glass_pane`, I = `iron_block`, M = `minecart`
- **Chaussons d’escalade** × 1 — `leather`, `leather`, `rabbit_hide`
- **Chaussons néoprène** × 1 — `X·X / XYX` où X = `dried_kelp`, Y = `slime_ball`
- **Chaussures à crampons** × 1 — `X·X / XYX` où X = `leather`, Y = `iron_ingot`
- **Chaussures de randonnée** × 1 — `leather_boots`, `leather`, `string`
- **Chaussures de ski** × 1 — `X·X / XYX` où X = `leather`, Y = `blue_wool`
- **Cheminée** × 2 — `S·S / S·S / SFS` où S = `stone_bricks`, F = `campfire`
- **Cible de biathlon** × 1 — `WBW / IBI` où W = `white_dye`, B = `black_concrete`, I = `iron_ingot`
- **Cordelette de piste** × 4 — `string`, `string`, `stick`, `orange_dye`
- **Couche de neige damée** × 6 — `CCC` où C = Neige damée
- **Dalle de lauze** × 6 — `TTT / PPP` où T = `cobbled_deepslate`, P = `spruce_planks`
- **Dameuse** × 1 — `GRG / III / BPB` où G = `glass_pane`, R = `red_dye`, I = `iron_block`, B = `minecart`, P = `piston`
- **Dameuse à treuil** × 1 — Dameuse, `iron_chain`, `iron_chain`, `piston`
- **Détecteur de victimes (DVA)** × 1 — `·O· / IRI / ·C·` où O = `orange_dye`, I = `iron_ingot`, R = `redstone`, C = `compass`
- **Doudoune d’expédition** × 1 — `X·X / XYX / XXX` où X = `leather`, Y = `iron_ingot`
- **Écrans de la salle de contrôle** × 1 — `GGG / IRI / III` où I = `iron_ingot`, G = `glass_pane`, R = `redstone_block`
- **Enseigne** × 2 — `III / PPP` où I = `iron_chain`, P = `spruce_planks`
- **Escalier de maintenance** × 8 — `B·· / BB· / IBB` où B = `iron_bars`, I = `iron_ingot`
- **Exploseur d'avalanche** × 1 — `RTR / IPI / ·I·` où R = `redstone`, T = `tnt`, I = `iron_ingot`, P = `piston`
- **Faîtage d’ardoise enneigé** × 6 — `SSS / PPP` où S = `snow_block`, P = `deepslate_tiles`
- **Faîtage de tuiles enneigé** × 6 — `SSS / PPP` où S = `snow_block`, P = `bricks`
- **Faîtage enneigé** × 6 — `SSS / PPP` où S = `snow_block`, P = `#planks`
- **Filet de sécurité** × 6 — `string`, `string`, `string`, `stick`, `stick`
- **Forfait** × 1 — `paper`, `blue_dye`, `iron_nugget`
- **Forfait montagne** × 1 — `paper`, `compass`, `snowball`
- **Garde-corps métallique** × 8 — `III / B·B` où I = `iron_ingot`, B = `iron_bars`
- **Garde-corps ouvragé** × 6 — `PSP / S·S` où P = `stripped_spruce_log`, S = `stick`
- **Gilet de sauvetage** × 1 — `O·O / OSO / OOO` où O = `orange_wool`, S = `string`
- **Hélicoptère** × 1 — `III / GBR / IMI` où I = `iron_ingot`, G = `glass`, B = `iron_block`, R = `red_dye`, M = `minecart`
- **Hélistation** × 1 — `YYY / YRY / YYY` où Y = `yellow_concrete`, R = `redstone_lamp`
- **Jalon bleu** × 4 — `D / S / S` où D = `blue_dye`, S = `stick`
- **Jalon rouge** × 4 — `D / S / S` où D = `red_dye`, S = `stick`
- **Jerrican** × 1 — `bucket`, `coal`, `coal`, `coal`
- **Lanterne de rue** × 2 — `·I· / NGN / ·I·` où I = `iron_ingot`, N = `iron_nugget`, G = `glowstone`
- **Luge en épicéa** × 1 — `spruce_slab`, `spruce_slab`, `iron_ingot`, `iron_ingot`
- **Manche à air** × 1 — `RWR / I··` où R = `red_wool`, W = `white_wool`, I = `iron_ingot`
- **Masque à oxygène** × 1 — `LGL / LCL` où L = `leather`, G = `glass_pane`, C = `copper_ingot`
- **Matelas de protection** × 4 — `WWW / WDW` où W = `#wool`, D = `red_dye`
- **Motoneige** × 1 — `R·G / IFI / SCS` où R = `red_dye`, G = `glass_pane`, I = `iron_ingot`, F = `furnace`, S = Skis polyvalents piste, C = `chest`
- **Motoneige de secours** × 1 — Motoneige, `yellow_dye`, `white_wool`, `red_dye`
- **Navette de station** × 1 — `GGG / WIW / M·M` où W = `white_dye`, I = `iron_block`, G = `glass_pane`, M = `minecart`
- **Neige damée** × 4 — `snow_block`, `snow_block`, `iron_nugget`
- **Panneau de direction** × 2 — `stick`, `stick`, `#planks`, `black_dye`
- **Panneau de signalisation** × 4 — `·Y· / YBY / ·I·` où Y = `yellow_dye`, B = `black_dye`, I = `iron_ingot`
- **Pantalon de ski** × 1 — `XYX / X·X / X·X` où X = `leather`, Y = `blue_wool`
- **Pantalon néoprène** × 1 — `XYX / X·X / X·X` où X = `dried_kelp`, Y = `slime_ball`
- **Parapente** × 1 — `OWB / SSS / ·L·` où O = `orange_wool`, W = `white_wool`, B = `light_blue_wool`, S = `string`, L = `leather`
- **Parasol** × 1 — `WRW / ·S· / ·S·` où W = `white_wool`, R = `red_wool`, S = `stick`
- **Passerelle métallique** × 8 — `BBB / I·I` où B = `iron_bars`, I = `iron_ingot`
- **Pavé déneigé** × 4 — `stone_bricks`, `andesite`, `cobblestone`, `gravel`
- **Pelle à neige** × 1 — `·I / I· / S·` où I = `iron_ingot`, S = `stick`
- **Perche à neige** × 1 — `·F· / ·I· / RBR` où I = `iron_ingot`, F = `snow_block`, B = `water_bucket`, R = `redstone`
- **Piolets de cascade** × 1 — `iron_pickaxe`, `leather`, `stick`
- **Piquet de slalom bleu** × 2 — `stick`, `stick`, `blue_wool`
- **Piquet de slalom rouge** × 2 — `stick`, `stick`, `red_wool`
- **Piste d’élan glacée** × 6 — `PPP` où P = `packed_ice`
- **Plan du domaine** × 1 — `map`, `snowball`, `red_dye`
- **Porte de géant bleue** × 2 — `stick`, `stick`, `stick`, `stick`, `blue_wool`
- **Porte de géant rouge** × 2 — `stick`, `stick`, `stick`, `stick`, `red_wool`
- **Portillon automatique** × 2 — `IRI / I·I` où I = `iron_ingot`, R = `redstone`
- **Portillon de remontée** × 1 — `III / ·R· / I·I` où I = `iron_ingot`, R = `redstone`
- **Portique d’arrivée** × 1 — `clock`, `red_dye`, `stone`
- **Portique de départ** × 1 — `clock`, `lime_dye`, `stone`
- **Poste de secours** × 1 — `golden_apple`, `red_dye`, `iron_ingot`
- **Poubelle** × 2 — `I·I / IGI / III` où I = `iron_nugget`, G = `green_dye`
- **Poulie motrice** × 1 — `III / IPI / IRI` où I = `iron_ingot`, P = `piston`, R = `redstone_block`
- **Prise d’escalade** × 8 — `clay_ball`, `clay_ball`, `stone_button`
- **Pupitre de remontée** × 1 — `GLG / IRI / III` où G = `glass_pane`, L = `lever`, I = `iron_ingot`, R = `redstone`
- **Quad** × 1 — `L·S / III / M·M` où L = `lever`, S = `saddle`, I = `iron_ingot`, M = `minecart`
- **Raft de canyon** × 1 — `spruce_boat`, `leather`, `string`
- **Rail de garage** × 6 — `III / ·C·` où I = `iron_ingot`, C = `iron_chain`
- **Rail de snowpark** × 4 — `III / Y·Y` où I = `iron_ingot`, Y = `yellow_dye`
- **Râtelier à skis** × 1 — `SSS / S·S / PPP` où S = `stick`, P = `spruce_planks`
- **Relais de rappel** × 2 — `iron_ingot`, `iron_chain`
- **Roues de guidage** × 1 — `III / PBP / III` où I = `iron_ingot`, P = `piston`, B = `iron_block`
- **Salopette d’alpinisme** × 1 — `XYX / X·X / X·X` où X = `leather`, Y = `iron_ingot`
- **Skis de fond** × 1 — `birch_planks`, `birch_planks`, `stick`, `stick`, `string`
- **Skis de freestyle** × 1 — Skis polyvalents piste, `lime_dye`, `slime_ball`
- **Skis de géant** × 1 — Skis polyvalents piste, `pink_dye`, `iron_ingot`
- **Skis de piste performance** × 1 — Skis polyvalents piste, `blue_dye`, `iron_nugget`
- **Skis de poudreuse** × 1 — Skis polyvalents piste, `purple_dye`, `feather`
- **Skis de randonnée (peaux)** × 1 — Skis polyvalents piste, `leather`, `string`
- **Skis de saut** × 1 — Skis polyvalents piste, `light_blue_dye`, `spruce_planks`
- **Skis de slalom** × 1 — Skis polyvalents piste, `red_dye`, `iron_nugget`
- **Skis de vitesse (KL)** × 1 — Skis polyvalents piste, `yellow_dye`, `iron_ingot`
- **Skis polyvalents piste** × 1 — `spruce_planks`, `spruce_planks`, `stick`, `stick`, `iron_ingot`
- **Skis tout-terrain** × 1 — Skis polyvalents piste, `lime_dye`, `iron_nugget`
- **Snowboard de freestyle** × 1 — Snowboard de piste, `lime_dye`, `slime_ball`
- **Snowboard de piste** × 1 — `spruce_planks`, `spruce_planks`, `leather`, `copper_ingot`
- **Snowboard de poudreuse** × 1 — Snowboard de piste, `purple_dye`, `feather`
- **Snowboard de slalom** × 1 — Snowboard de piste, `red_dye`, `iron_nugget`
- **Sonde à avalanche** × 1 — `stick`, `stick`, `iron_nugget`, `red_dye`
- **Stalactites de glace** × 6 — `III / ·I·` où I = `ice`
- **Station de tension** × 1 — `IPI / I·I / IBI` où I = `iron_ingot`, P = `piston`, B = `iron_block`
- **Station motrice** × 1 — `IRI / PDP / III` où I = `iron_ingot`, R = `redstone_block`, P = `piston`, D = `iron_block`
- **Sweat de rider** × 1 — `X·X / XYX / XXX` où X = `#wool`, Y = `leather`
- **Table de terrasse** × 2 — `PPP / S·S` où P = `spruce_planks`, S = `stick`
- **Tableau des compétitions** × 1 — `PPP / PGP / S·S` où P = `spruce_planks`, G = `gold_ingot`, S = `stick`
- **Tapis d’embarquement** × 6 — `WWW / SRS` où W = `black_wool`, S = `stone`, R = `redstone`
- **Téléphone de montagne** × 1 — `IGI / IRI / ICI` où I = `iron_nugget`, G = `glass_pane`, R = `redstone`, C = `compass`
- **Tête de pylône** × 4 — `III / ·B·` où I = `iron_ingot`, B = `iron_bars`
- **Tête de pylône en compression** × 2 — `·B· / III` où I = `iron_ingot`, B = `iron_bars`
- **Toboggan naturel** × 4 — `prismarine_shard`, `smooth_stone`, `slime_ball`
- **Toit d’ardoise enneigé** × 4 — `S·· / PS· / PPS` où S = `snow_block`, P = `deepslate_tiles`
- **Toit de lauze** × 8 — `T·· / PT· / PPT` où T = `cobbled_deepslate`, P = `spruce_planks`
- **Toit de tuiles enneigé** × 4 — `S·· / PS· / PPS` où S = `snow_block`, P = `bricks`
- **Toit enneigé** × 4 — `S·· / PS· / PPS` où S = `snow_block`, P = `#planks`
- **Traceur de slalom** × 1 — `stick`, `amethyst_shard`, `redstone`
- **Train de galets** × 2 — `ISI / KKK` où I = `iron_ingot`, S = `iron_bars`, K = `dried_kelp`
- **Traîneau d'évacuation** × 1 — Luge en épicéa, `orange_dye`, `white_wool`
- **Transat** × 2 — `W·· / SWS / S·S` où W = `#wool`, S = `stick`
- **Tube de pylône** × 16 — `I·I / I·I / I·I` où I = `iron_ingot`
- **Tube de pylône incliné** × 3 — `I·· / ·I· / ··I` où I = Tube de pylône
- **Veste de ski** × 1 — `X·X / XYX / XXX` où X = `leather`, Y = `blue_wool`
- **Veste néoprène** × 1 — `X·X / XYX / XXX` où X = `dried_kelp`, Y = `slime_ball`
- **Volets en bois** × 4 — `PGP / PGP` où P = `spruce_planks`, G = `green_dye`
- **VTT de descente** × 1 — `O·L / III / SLS` où O = `orange_dye`, L = `leather`, I = `iron_ingot`, S = `iron_nugget`
- **VTT électrique** × 1 — VTT de descente, `redstone_block`, `copper_ingot`
- **Wingsuit et parachute** × 1 — `yellow_wool`, `yellow_wool`, `leather`, `leather`, `phantom_membrane`
