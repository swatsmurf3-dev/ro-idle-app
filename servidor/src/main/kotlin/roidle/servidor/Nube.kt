package roidle.servidor

/**
 * La nube de la máquina (v1.314), por lo que dice su placa (los datos DMI de `/sys/class/dmi/id`, los mismos con que la reconoce cloud-init,
 * el que prepara la máquina al arrancar): con ella, `roidle` dice cuánto da gratis de lo que sale de la máquina y, en Oracle, si la podría
 * contar como inactiva ([Programa.enOracle]).
 */
enum class Nube(val nombre: String, val gratisAlMes: Long) {
    /** Oracle Cloud: lo gratis para siempre («Always Free») da 10 TB al mes de lo que sale. Su placa dice «OracleCloud.com». */
    ORACLE("Oracle", 10L shl 40),

    /** Google Cloud: su nivel gratuito da 1 GB al mes de lo que sale. Su placa dice «Google Compute Engine». */
    GOOGLE("Google", 1L shl 30);

    companion object {
        /** La nube de [maquina], o null si no es ninguna de las dos (una computadora en casa, otra nube) o no se sabe. */
        fun de(maquina: Maquina): Nube? {
            fun placa(dato: String): String? = try {
                maquina.archivo("/sys/class/dmi/id/$dato").readText().trim()
            } catch (e: Exception) { null }
            return when {
                placa("chassis_asset_tag") == "OracleCloud.com" -> ORACLE
                placa("product_name") == "Google Compute Engine" -> GOOGLE
                else -> null
            }
        }
    }
}
