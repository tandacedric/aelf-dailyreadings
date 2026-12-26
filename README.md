<p align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" width="96" alt="Icône de l’application">
</p>

<h1 align="center">AELF – Bible et lectures du jour</h1>

<p align="center">
  La messe, la liturgie des heures et la Bible sur Android.<br>
  À lire, à écouter, à annoter, à partager.
</p>

<p align="center">
  <img src="docs/images/accueil.png" width="23%" alt="L’accueil, avec l’Évangile du jour">
  <img src="docs/images/evangile.png" width="23%" alt="L’Évangile, présenté comme à la messe">
  <img src="docs/images/mot-a-mot.png" width="23%" alt="La lecture à voix haute, mot à mot">
  <img src="docs/images/sombre.png" width="23%" alt="L’accueil en mode sombre">
</p>

Cette version est une refonte de l’application
[AELF – Lectures du jour](https://github.com/HackMyChurch/aelf-dailyreadings) : nouveau design, lecture à
voix haute, carnet de notes, surlignage et rappels de l’Évangile.

## Sommaire

- [Les nouveautés](#les-nouveautés)
- [Installer](#installer)
- [Mode d’emploi](#mode-demploi)
  - [Se repérer](#se-repérer)
  - [Lire la messe et les offices](#lire-la-messe-et-les-offices)
  - [Écouter](#écouter)
  - [Lire la Bible](#lire-la-bible)
  - [Surligner et annoter](#surligner-et-annoter)
  - [Tenir son carnet](#tenir-son-carnet)
  - [Garder un texte](#garder-un-texte)
  - [Recevoir les rappels](#recevoir-les-rappels)
  - [Retrouver les Évangiles manqués](#retrouver-les-évangiles-manqués)
  - [Copier et partager](#copier-et-partager)
  - [Trouver une parole pour ce que je vis](#trouver-une-parole-pour-ce-que-je-vis)
  - [Changer les couleurs et la police](#changer-les-couleurs-et-la-police)
  - [Lire sans réseau](#lire-sans-réseau)
- [Questions fréquentes](#questions-fréquentes)
- [Versions d’Android](#versions-dandroid)
- [Vie privée](#vie-privée)
- [Pour les développeurs](#pour-les-développeurs)
- [Contribuer](#contribuer)
- [Crédits et licence](#crédits-et-licence)

## Les nouveautés

| | Avant | Maintenant |
| --- | --- | --- |
| **Design** | Barre noire, onglets rouges, menu latéral | Pages calmes, cinq rubriques en bas de l’écran, six palettes, cinq polices |
| **Évangile** | Titre, référence et texte | L’ordre de la messe : titre, « Écoutons l’Évangile… », acclamation, texte, « Acclamons la Parole de Dieu » |
| **Écoute** | – | Lecture à voix haute partout, mot suivi à l’écran, choix de la voix et de la vitesse, audio à télécharger |
| **Surlignage** | Signets dans la Bible | Six couleurs avec un sens, une note sur chaque passage, à la messe, dans les offices et dans la Bible |
| **Notes** | – | Un carnet : écrire, dicter ou enregistrer sa voix |
| **Rappels** | – | Aux heures choisies, seulement si l’Évangile n’est pas encore lu, avec une bulle à l’écran |
| **Évangiles manqués** | – | La liste de ceux qui restent à lire, et un rappel après deux jours |
| **Copie** | Le titre et la référence restaient hors de la sélection | Tout se sélectionne, et un bouton copie le texte entier |

<table align="center">
  <tr>
    <th>Avant</th>
    <th>Maintenant</th>
  </tr>
  <tr>
    <td align="center"><img src="fastlane/metadata/android/fr/phoneScreenshots/01.png" width="260" alt="L’ancienne page de l’Évangile"></td>
    <td align="center"><img src="docs/images/evangile.png" width="196" alt="La nouvelle page de l’Évangile"></td>
  </tr>
</table>

## Installer

Il faut un téléphone sous **Android 7.0 ou plus récent**.

1. Construis le fichier APK (voir [Pour les développeurs](#pour-les-développeurs)) ou demande-le à une
   personne qui l’a construit.
2. Copie-le sur le téléphone et ouvre-le.
3. Android demande l’autorisation d’installer une application venue d’ailleurs que le Play Store : accepte.

> [!IMPORTANT]
> Cette version porte le même identifiant que l’application officielle, mais pas la même signature. Android
> refuse donc de l’installer par-dessus : il faut d’abord désinstaller l’application officielle, ce qui
> efface ses signets et ses réglages.

Pour l’application officielle, passe par
[Google Play](https://play.google.com/store/apps/details?id=co.epitre.aelf_lectures) ou
[F-Droid](https://f-droid.org/packages/co.epitre.aelf_lectures/). Elle ne contient pas les nouveautés
décrites ici.

## Mode d’emploi

### Se repérer

Cinq rubriques, toujours en bas de l’écran :

| Rubrique | Ce qu’on y trouve |
| --- | --- |
| **Aujourd’hui** | L’Évangile du jour, l’office du moment, la reprise de la Bible, la question du jour |
| **Prier** | La messe et tous les offices, jour par jour |
| **Bible** | Tous les livres, les psaumes, la recherche |
| **Carnet** | Tes notes, écrites ou parlées |
| **Ma liste** | Les textes à lire, tes favoris, tes passages surlignés |

Sous chaque texte, une barre rassemble les actions : **Écouter**, ajouter aux favoris (cœur), garder à lire
plus tard (signet), prendre une note (crayon), copier, et **…** pour le reste.

### Lire la messe et les offices

<p align="center">
  <img src="docs/images/prier.png" width="23%" alt="La page Prier">
  <img src="docs/images/premiere-lecture.png" width="23%" alt="La première lecture">
  <img src="docs/images/evangile.png" width="23%" alt="Le début de l’Évangile">
  <img src="docs/images/evangile-fin.png" width="23%" alt="La fin de l’Évangile">
</p>

1. Ouvre **Prier** et choisis un jour. Le calendrier en haut à droite permet d’aller plus loin.
2. Touche une lecture ou un office.
3. Pour passer à un autre texte de la même messe, touche le titre en haut de la page.

Si le calendrier affiché n’est pas celui de ton pays, touche **Calendrier** sous le nom du jour : France,
Belgique, Luxembourg, Suisse, Canada, Monaco, Afrique ou romain.

À la fin de l’Évangile, **J’ai lu** le marque comme lu. L’application le fait aussi toute seule quand tu as
pris le temps de descendre jusqu’au bout, ou que tu l’as écouté en entier.

### Écouter

<p align="center">
  <img src="docs/images/mot-a-mot.png" width="23%" alt="Le mot prononcé est mis en évidence">
  <img src="docs/images/lecteur.png" width="23%" alt="Le lecteur, avec la vitesse et la voix">
  <img src="docs/images/voix.png" width="23%" alt="Le choix de la voix">
  <img src="docs/images/menu.png" width="23%" alt="Le menu, avec le téléchargement de l’audio">
</p>

- Touche **Écouter** sous un texte. La phrase lue ressort, le mot prononcé est surligné, et la page défile
  avec la voix.
- **Tout écouter**, dans **Prier**, enchaîne toute la messe.
- La lecture continue écran éteint. Les commandes restent dans les notifications.
- Touche les réglages du lecteur (les trois curseurs) pour changer la **vitesse** ou la **voix**. Touche une
  voix pour l’entendre avant de la choisir.
- **… → Télécharger l’audio** crée un fichier `.m4a` dans le dossier `Music/AELF` du téléphone. Tu peux
  l’écouter sans réseau ou l’envoyer à quelqu’un.

Les voix sont celles du téléphone. S’il n’en a pas en français, l’application propose d’en installer une.

### Lire la Bible

<p align="center">
  <img src="docs/images/bible.png" width="23%" alt="Les livres de la Bible">
  <img src="docs/images/verset.png" width="23%" alt="Un verset ouvert par sa référence">
</p>

- Choisis un livre puis un chapitre, ou reprends là où tu t’es arrêté.
- Dans la recherche, écris un mot, une expression ou une référence comme `Jn 3, 16` ou `Mt 5, 28`. Le verset
  demandé s’ouvre avec un fond coloré et son numéro en évidence.
- Dans une lecture de la messe, touche la référence à droite du titre pour ouvrir le passage dans la Bible.

### Surligner et annoter

<p align="center">
  <img src="docs/images/surligner-bible.png" width="23%" alt="Des versets surlignés dans la Bible">
  <img src="docs/images/surligner-evangile.png" width="23%" alt="Des passages surlignés dans l’Évangile">
  <img src="docs/images/surlignes.png" width="23%" alt="La liste des passages surlignés">
</p>

1. Appuie longuement sur un mot et étends la sélection.
2. Touche **Surligner**.
3. Choisis une couleur. Pour écrire une question ou une remarque, touche **Annoter**.

Dans la Bible et les psaumes, touche un **numéro de verset** pour surligner tout le verset.

Chaque couleur a un sens, que tu peux changer (icône de palette dans **Ma liste → Surlignés**) :

| Couleur | Sens au départ |
| --- | --- |
| Jaune | Important |
| Orange | À demander |
| Rose | Ça me touche |
| Violet | Pour prier |
| Bleu | À relire |
| Vert | À vivre |

Tout se retrouve dans **Ma liste → Surlignés**. Tu peux filtrer par couleur ou par livre, ranger
dans l’ordre de la Bible, écouter un passage ou partager la liste.

> **Exemple.** Surligne en orange ce que tu ne comprends pas pendant la semaine. Le dimanche, ouvre
> « À demander » : tes questions sont prêtes.

### Tenir son carnet

<p align="center">
  <img src="docs/images/carnet.png" width="23%" alt="Le carnet">
  <img src="docs/images/mes-notes.png" width="23%" alt="La liste des notes">
  <img src="docs/images/note.png" width="23%" alt="Une note mise en forme">
  <img src="docs/images/note-audio.png" width="23%" alt="Une note avec un enregistrement">
</p>

Commence par choisir ce que tu veux noter : **Ce que j’ai compris**, **Ce que je n’ai pas compris**,
**À éclaircir** ou **Ma messe, ma journée**. Ensuite, trois façons de faire :

- **Écrire**, avec du gras, de l’italique, du souligné, du surligné, des titres, des listes et des citations ;
- **Dicter** : tu parles, le texte s’écrit ;
- **Audio** : ta voix est enregistrée et jointe à la note.

Le crayon sous une lecture crée une note reliée à ce texte. Les questions sans réponse restent dans
**À éclaircir** jusqu’à ce que tu touches **C’est éclairci**.

### Garder un texte

<p align="center">
  <img src="docs/images/a-lire.png" width="23%" alt="Les textes à lire">
  <img src="docs/images/favoris.png" width="23%" alt="Les favoris">
</p>

- Le **signet** garde un texte pour plus tard, dans **À lire**. Une fois lu, touche **J’ai lu**.
- Le **cœur** l’ajoute à tes **favoris**.

Les textes gardés restent lisibles sans réseau.

### Recevoir les rappels

<p align="center">
  <img src="docs/images/alerte.png" width="31%" alt="L’alerte de l’Évangile du jour">
  <img src="docs/images/bulle.png" width="31%" alt="La bulle de l’Évangile du jour">
  <img src="docs/images/alerte-partage.png" width="31%" alt="Le rappel de partage">
</p>
<p align="center">
  <img src="docs/images/rappels.png" width="23%" alt="La liste des rappels">
  <img src="docs/images/bulle-ouverte.png" width="23%" alt="L’Évangile lu dans la bulle">
</p>

Ouvre **Mes rappels** avec la cloche de **Ma liste**. L’accueil propose aussi de créer ces quatre rappels d’un
coup :

| Heure | Rappel | Quand il sonne |
| --- | --- | --- |
| 7 h 00 | Évangile du jour | S’il n’est pas encore lu |
| 9 h 00 | Partager l’Évangile | S’il n’est pas encore partagé |
| 13 h 00 | Évangile du jour | S’il n’est toujours pas lu |
| 19 h 00 | Évangiles pas encore lus | Après deux jours sans lire |

- **Changer une heure ou les jours** : touche le rappel.
- **Ajouter une heure** : touche **Créer un rappel**. Tu peux en avoir autant que tu veux, aussi pour la messe,
  chaque office ou ta liste à lire.
- **Voir ce que ça donne** : touche **Essayer** et quitte l’application. L’alerte arrive cinq secondes après.

L’alerte apparaît même quand l’application est fermée. Depuis l’alerte, tu peux **écouter**, dire
**J’ai lu**, **partager**, ou la toucher pour tout ouvrir.

**La bulle.** À partir d’Android 11, l’Évangile peut flotter au-dessus des autres applications. Dans
**Mes rappels**, touche **Activer la bulle** et choisis « Toutes les conversations ». Touche ensuite la bulle
pour lire, écouter, copier ou partager sans quitter ce que tu fais.

**La question du jour.** À 12 h 30, 17 h et 20 h 30, l’application demande « As-tu médité l’Évangile du
jour ? » jusqu’à ce que tu répondes oui. Elle se tait si un rappel de l’Évangile est prévu autour de la même
heure. Un interrupteur dans **Mes rappels** la désactive.

### Retrouver les Évangiles manqués

<p align="center">
  <img src="docs/images/pas-encore-lus.png" width="23%" alt="Les Évangiles pas encore lus">
</p>

**Évangiles pas encore lus**, sur l’accueil et dans **Ma liste**, montre ceux des 30 derniers jours, à partir
de ta première utilisation de cette version. Tu peux les lire un par un, **tout écouter** à la suite, ou
repartir de zéro avec **Tout est lu**.

### Copier et partager

- **Tout le texte** : l’icône de copie sous la lecture prend le titre, la référence et le texte.
- **Un passage** : appuie longuement, étends la sélection, puis **Copier** ou **Partager**.
- **L’Évangile du jour** : **Partager** sur l’accueil, à la fin de l’Évangile, dans l’alerte ou dans la bulle.

Le rappel de 9 h propose trois réponses : **Je partage** ouvre la liste de tes applications, **Copier** met le
texte dans le presse-papiers, **Déjà partagé** arrête le rappel pour la journée.

### Trouver une parole pour ce que je vis

<p align="center">
  <img src="docs/images/accueil-question.png" width="23%" alt="« Comment vas-tu ? » sur l’accueil">
  <img src="docs/images/comment-vas-tu.png" width="23%" alt="Des paroles pour l’inquiétude">
</p>

Sur l’accueil, réponds à **Comment vas-tu ?** : inquiet, triste, seul, fatigué, en deuil, en colère, besoin
d’espoir, envie de dire merci… L’application propose quelques passages de la Bible à lire ou à écouter, et une
minute de respiration pour se poser.

### Changer les couleurs et la police

<p align="center">
  <img src="docs/images/apparence.png" width="23%" alt="La page Apparence">
  <img src="docs/images/couleurs-polices.png" width="23%" alt="Les couleurs et les polices">
  <img src="docs/images/sombre-evangile.png" width="23%" alt="L’Évangile en mode sombre">
</p>

Touche la palette sur l’accueil, ou **Aa** au-dessus d’un texte :

- **Couleurs** : Lin, Ciel, Terre, Lavande, Papier, Pierre ;
- **Lumière** : claire, sombre, ou comme le téléphone ;
- **Police** : Hanken Grotesk, Nunito, Montserrat, Lora, Atkinson Hyperlegible (pensée pour les yeux fatigués) ;
- **Taille du texte**, aussi avec deux doigts sur la page, et **espace entre les lignes**.

### Lire sans réseau

La Bible est dans l’application. La messe et les offices se téléchargent à l’avance : dans les **Réglages**
(roue dentée de l’accueil), **Mode hors connexion**, choisis quoi télécharger, combien de temps à l’avance, et
si cela doit se faire seulement en Wi-Fi.

## Questions fréquentes

**Je ne reçois pas les rappels.**
Ouvre **Mes rappels** : s’il manque une autorisation, la page l’indique avec un bouton pour la donner. Certains
téléphones arrêtent aussi les applications pour économiser la batterie. Dans ce cas, retire l’application de
l’économie de batterie dans les réglages du téléphone.

**Les rappels arrivent en retard.**
Autorise les alarmes : le bouton est dans **Mes rappels**.

**La bulle n’apparaît pas.**
Elle demande Android 11 et le réglage « Toutes les conversations ». Certaines marques la présentent autrement ou
ne la proposent pas. L’alerte en haut de l’écran, elle, n’a pas besoin de ce réglage.

**« Écouter » ne dit rien.**
Vérifie le volume du son multimédia, puis qu’une voix française est installée : **Voix** dans le lecteur, puis
**Installer d’autres voix**.

**J’ai marqué un Évangile comme lu par erreur.**
À la fin du texte, touche de nouveau le bouton **Évangile lu** : il redevient **J’ai lu**.

## Versions d’Android

| Fonction | Version nécessaire |
| --- | --- |
| Lire, écouter, surligner, noter, rappels | Android 7.0 |
| Bulle au-dessus des applications | Android 11 |
| Dictée traitée sur le téléphone, sans réseau | Android 12, selon le téléphone |
| Autorisation demandée pour les notifications | Android 13 et plus |

Cette version a été testée sur un émulateur Pixel 9 Pro sous Android 17.

## Vie privée

- Internet sert à charger les textes de la messe et des offices.
- Tes notes, tes enregistrements et tes surlignages restent sur le téléphone, sauf si tu les partages.
- Si la sauvegarde Android est activée sur ton téléphone, elle copie aussi tes notes et tes surlignages dans ton
  compte. Les enregistrements audio en sont exclus.
- La dictée utilise la reconnaissance vocale du téléphone. Elle se fait sur l’appareil quand il le permet ;
  sinon, ta voix passe par le service de reconnaissance du téléphone, souvent celui de Google.
- Il n’y a ni publicité ni compte à créer.

| Autorisation | Pourquoi |
| --- | --- |
| Notifications | Afficher les rappels |
| Alarmes | Les faire sonner à l’heure exacte |
| Micro | Dicter et enregistrer une note, seulement quand tu le demandes |

## Pour les développeurs

### Construire l’application

Il faut Android Studio (ou un JDK 17 et le SDK Android), la plateforme Android 37 et le NDK `28.2.13676358`.

```bash
git clone -b refonte-ecoute-carnet https://github.com/tandacedric/aelf-dailyreadings.git
cd aelf-dailyreadings
```

Installer la version de développement sur un téléphone branché ou un émulateur :

```bash
./gradlew :app:installDebug
```

Lancer les tests :

```bash
./gradlew :app:testDebugUnitTest
```

Construire la version finale :

```bash
./gradlew :app:assembleRelease
```

Le fichier se trouve dans `app/build/outputs/apk/release/`. Il n’est **pas signé** : le projet ne contient aucune
clé. Signe-le avec la tienne avant de l’installer, et garde-la hors du dépôt :

```bash
apksigner sign --ks ma-cle.jks --out aelf.apk app/build/outputs/apk/release/app-release-unsigned.apk
```

### Se retrouver dans le code

Java et Kotlin. Les écrans récents sont en Jetpack Compose, et les textes s’affichent dans une WebView. Tout se
trouve dans `app/src/main/java/co/epitre/aelf_lectures/` :

| Dossier | Rôle |
| --- | --- |
| `home`, `pray`, `library`, `mood` | Les écrans Aujourd’hui, Prier, Ma liste et Comment vas-tu ? |
| `bible` | Les livres, les chapitres, la recherche et l’enregistrement des passages |
| `lectures`, `sync` | La messe et les offices : chargement, cache, téléchargement à l’avance |
| `gospel` | L’Évangile lu, partagé ou manqué |
| `reminders` | Les rappels, les alertes, la bulle et la question du jour |
| `speech` | La lecture à voix haute, le suivi des mots, l’export audio |
| `highlights` | Le surlignage et les annotations |
| `notes` | Le carnet, la dictée et les enregistrements |
| `ui`, `shell`, `components` | Couleurs, polices, icônes, barres et pages de lecture |

Le comportement des pages de lecture est dans `app/src/main/assets/js`, leur mise en forme dans
`app/src/main/assets/css`.

Le code du serveur est dans un autre dépôt :
[aelf-dailyreadings-server](https://github.com/HackMyChurch/aelf-dailyreadings-server). Pour utiliser un serveur
de test, change **Adresse du serveur** dans les réglages, partie **Testeurs**.

## Contribuer

- Pour cette version : propose un changement avec une
  [pull request](https://github.com/tandacedric/aelf-dailyreadings/pulls).
- Pour l’application d’origine : [signale un problème ou propose une idée](https://github.com/HackMyChurch/aelf-dailyreadings/issues).
- Et surtout : en parler autour de toi.

## Crédits et licence

- Textes et logo reproduits avec l’aimable autorisation de l’[AELF](https://www.aelf.org), l’Association
  épiscopale liturgique pour les pays francophones.
- Application d’origine : Jean-Tiare Le Bigot et les contributeurs de HackMyChurch.
- Icônes : [Hugeicons](https://hugeicons.com), licence MIT.
- Polices : Hanken Grotesk, Nunito, Montserrat, Lora et Atkinson Hyperlegible. Leurs licences sont dans
  `app/src/main/assets/fonts/licenses`.

Code sous [licence MIT](LICENSE), 2013-2018 Jean-Tiare Le Bigot.
