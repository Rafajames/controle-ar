package br.com.controlear.ir

data class ScanCandidate(
    val id: String,
    val protocol: String,
    val model: GreeEncoder.Model,
    val description: String
)

object ScanCandidates {
    // O código Mi Remote "Gree 21" é somente uma pista. Não é tratado como
    // identificação de fabricante nem como evidência de compatibilidade.
    val firstPass = listOf(
        ScanCandidate("gree-yaw1f", "GREE", GreeEncoder.Model.YAW1F, "Gree compatível YAW1F"),
        ScanCandidate("gree-ybofb", "GREE", GreeEncoder.Model.YBOFB, "Gree compatível YBOFB"),
        ScanCandidate("gree-yx1fsf", "GREE", GreeEncoder.Model.YX1FSF, "Gree compatível YX1FSF")
    )
}
