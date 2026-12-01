package br.com.controlear.ir

data class ScanCandidate(
    val id: String,
    val protocol: String,
    val model: GreeEncoder.Model,
    val description: String,
    val source: String
)

object ScanCandidates {
    // As três variantes reais do encoder Gree documentadas. Elas não equivalem
    // a 42 códigos de controle remoto e não devem ser apresentadas como tal.
    // "Gree 21" do Mi Remote continua sendo uma pista não decodificada.
    val firstPass = listOf(
        ScanCandidate("gree-yaw1f", "GREE", GreeEncoder.Model.YAW1F, "Gree · YAW1F", "IRremoteESP8266 / ir_Gree"),
        ScanCandidate("gree-ybofb", "GREE", GreeEncoder.Model.YBOFB, "Gree · YBOFB", "IRremoteESP8266 / ir_Gree"),
        ScanCandidate("gree-yx1fsf", "GREE", GreeEncoder.Model.YX1FSF, "Gree · YX1FSF", "IRremoteESP8266 / ir_Gree")
    )
}
