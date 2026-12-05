package com.miaad.iso8583TCPSocket;

import java.security.GeneralSecurityException;
import javax.net.ssl.X509KeyManager;

/** Supplies the client certificate chain and key through JSSE, including Keystore-backed keys. */
public interface ClientIdentityProvider {
    X509KeyManager createKeyManager() throws GeneralSecurityException;
}
