package nc.kasup.noctis.domain

data class Technique(val name: String, val instruction: String, val dreamHint: String)

val TECHNIQUES = listOf(
    Technique("Compter ses doigts", "Regardez une main, puis comptez les doigts un à un, lentement.", "En rêve, il y en a souvent trop, ou ils changent."),
    Technique("Se pincer le nez", "Fermez la bouche, pincez-vous le nez et essayez d’inspirer.", "En rêve, l’air passe quand même."),
    Technique("Relire un texte", "Lisez quelques mots, détournez les yeux, puis relisez-les.", "En rêve, le texte change ou se brouille."),
    Technique("Regarder l’heure", "Regardez l’heure, détournez les yeux, puis regardez-la à nouveau.", "En rêve, l’heure saute ou n’a pas de sens."),
    Technique("Traverser sa paume", "Poussez un doigt contre la paume de l’autre main, en imaginant qu’il la traverse.", "En rêve, il peut passer au travers."),
    Technique("Se regarder dans un miroir", "Observez votre visage dans un miroir ou un reflet.", "En rêve, le reflet est souvent déformé."),
    Technique("Allumer la lumière", "Actionnez un interrupteur et regardez si l’éclairage suit.", "En rêve, la lumière répond mal."),
    Technique("Sauter sur place", "Faites un petit saut et sentez la retombée.", "En rêve, on retombe trop lentement, ou pas du tout."),
)

data class Question(val title: String, val help: String)

val ANALYSIS = listOf(
    Question("Où suis-je ?", "Décrivez le lieu : la lumière, les sons, les odeurs."),
    Question("Comment suis-je arrivé ici ?", "Remontez le fil de la dernière heure. En rêve, le début manque souvent."),
    Question("Que faisais-je juste avant ?", "Cherchez un enchaînement logique, ou un trou."),
    Question("Qu’est-ce qui est inhabituel ?", "Une personne, un objet, une taille, une couleur qui n’est pas à sa place."),
    Question("Qu’est-ce que je ressens ?", "Une émotion plus forte que la situation est un signe de rêve fréquent."),
)

data class BodyStep(val name: String, val instruction: String)

val BODY_STEPS = listOf(
    BodyStep("Les pieds", "Sentez leur contact avec le sol ou le drap, leur chaleur, leur poids."),
    BodyStep("Les jambes", "Remontez des chevilles aux cuisses. Laissez-les peser."),
    BodyStep("Le bassin et le dos", "Sentez ce qui vous porte, point par point."),
    BodyStep("Le ventre", "Suivez le souffle qui le soulève, sans le changer."),
    BodyStep("Les mains et les bras", "Percevez les paumes, puis chaque doigt, sans bouger."),
    BodyStep("Les épaules et la nuque", "Relâchez-les à chaque expiration."),
    BodyStep("Le visage", "Desserrez la mâchoire, le front, le contour des yeux."),
    BodyStep("Le corps entier", "Habitez tout le corps à la fois. Vous êtes ici, maintenant."),
)

val EMOTIONS = listOf("Joie", "Calme", "Émerveillement", "Amour", "Liberté", "Curiosité", "Confusion", "Tristesse", "Colère", "Honte", "Peur", "Terreur")

val TRIGGERS = listOf("Test de la réalité", "Signe de rêve", "Spontané", "Rendormissement", "Endormissement conscient", "Pendant le cauchemar")
