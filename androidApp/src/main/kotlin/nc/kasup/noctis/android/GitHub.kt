package nc.kasup.noctis.android

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import nc.kasup.noctis.domain.Release
import nc.kasup.noctis.domain.parseRelease

/** Un échec dont le message peut être montré tel quel. */
class UpdateException(message: String, val badToken: Boolean = false) : IOException(message)

/** [expires] : la fin de l'accès, telle que GitHub l'écrit (« 2027-12-31 03:59:32 UTC »). */
class Found(val release: Release?, val expires: String?)

/**
 * Lit les versions sur GitHub. L'essai passe par l'API, avec l'accès de la personne, dans un dépôt privé ;
 * la version publique lit les fichiers joints à la dernière « Release », sans accès.
 */
class GitHub(private val trial: Boolean, private val apiHost: String = "https://api.github.com") {
    private fun url(file: String) =
        if (trial) "$apiHost/repos/KasupNC/noctis-test/contents/$file?ref=main"
        else "https://github.com/KasupNC/noctis-download/releases/latest/download/$file"

    private fun <T> get(file: String, token: String?, read: (HttpURLConnection) -> T): T {
        val c = URL(url(file)).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.useCaches = false
            c.setRequestProperty("User-Agent", "Noctis")
            if (trial) {
                // L'accès ne doit suivre aucune redirection vers un autre serveur.
                c.instanceFollowRedirects = false
                c.setRequestProperty("Accept", "application/vnd.github.raw+json")
                c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                c.setRequestProperty("Authorization", "Bearer $token")
            }
            return when (val code = c.responseCode) {
                200 -> read(c)
                401 -> throw UpdateException("GitHub refuse cet accès : il est mal copié, expiré ou supprimé.", badToken = true)
                403, 429 -> throw UpdateException("GitHub refuse la demande pour l’instant. Réessayez dans une heure.")
                404 -> throw UpdateException(
                    if (trial) "Cet accès ne peut pas lire «\u00A0noctis-test\u00A0». Choisissez ce dépôt et la permission «\u00A0Contents\u00A0» en lecture." else "Aucune version publiée pour l’instant.",
                    badToken = trial,
                )
                else -> throw UpdateException("GitHub ne répond pas correctement (code $code). Réessayez plus tard.")
            }
        } finally {
            c.disconnect()
        }
    }

    fun latest(token: String?): Found = get("version.json", token) { c ->
        val text = c.inputStream.use { it.readNBytesCompat(100_000) }.decodeToString()
        Found(parseRelease(text) ?: throw UpdateException("La description de la nouvelle version est illisible."), c.getHeaderField("GitHub-Authentication-Token-Expiration"))
    }

    /** Télécharge vers [target], qui n'existe à la fin que si le fichier est exactement celui annoncé. */
    fun download(release: Release, token: String?, target: File, onProgress: (Float) -> Unit) {
        if (target.exists() && target.length() == release.size && sha256(target) == release.sha256) return
        target.delete()
        val part = File(target.path + ".part")
        try {
            get(release.file, token) { c ->
                val digest = MessageDigest.getInstance("SHA-256")
                var total = 0L
                c.inputStream.use { input ->
                    part.outputStream().use { out ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            total += n
                            if (total > release.size) break
                            digest.update(buffer, 0, n)
                            out.write(buffer, 0, n)
                            onProgress(total.toFloat() / release.size)
                        }
                    }
                }
                if (total != release.size || digest.digest().hex() != release.sha256)
                    throw UpdateException("Le fichier reçu est incomplet ou abîmé. Rien n’a été installé, réessayez.")
            }
            if (!part.renameTo(target)) throw UpdateException("Le fichier n’a pas pu être enregistré. Vérifiez l’espace libre du téléphone.")
        } finally {
            part.delete()
        }
    }
}

private fun java.io.InputStream.readNBytesCompat(max: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (out.size() < max) {
        val n = read(buffer)
        if (n < 0) break
        out.write(buffer, 0, n)
    }
    return out.toByteArray()
}

private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }

private fun sha256(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
    }
    return digest.digest().hex()
}
