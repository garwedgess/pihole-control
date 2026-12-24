package eu.wedgess.piholecontrol.data.mappers

import eu.wedgess.piholecontrol.Connection
import eu.wedgess.piholecontrol.data.db.hasClearText
import eu.wedgess.piholecontrol.data.security.SecretCipher
import eu.wedgess.piholecontrol.data.security.SecretException
import eu.wedgess.piholecontrol.data.security.SecretField
import eu.wedgess.piholecontrol.domain.model.ConnectionEntity
import eu.wedgess.piholecontrol.domain.model.CredentialProblem

/** Clear text that an earlier version left is never used. It only says that the connection is not secured yet. */
fun Connection.toEntity(cipher: SecretCipher): ConnectionEntity {
    var password = ""
    var authPassword = ""
    val problem = if (hasClearText) {
        CredentialProblem.NotYetSecured
    } else {
        try {
            password = cipher.decrypt(EncryptedPassword, Id, SecretField.Password)
            authPassword = cipher.decrypt(EncryptedAuthPassword, Id, SecretField.ProxyPassword)
            null
        } catch (failure: SecretException) {
            password = ""
            failure.failure.problem
        }
    }
    return ConnectionEntity(
        id = Id,
        name = Name,
        protocol = Protocol,
        host = Host,
        port = Port,
        password = password,
        apiPath = ApiPath,
        authUsername = AuthUserName,
        authPassword = authPassword,
        trustAllCerts = TrustAllCerts,
        isDeleted = IsDeleted,
        isActive = Active,
        credentialProblem = problem
    )
}
