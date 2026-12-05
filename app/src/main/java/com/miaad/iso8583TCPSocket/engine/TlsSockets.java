package com.miaad.iso8583TCPSocket.engine;

import android.os.Build;

import com.miaad.iso8583TCPSocket.IsoConfig;
import com.miaad.iso8583TCPSocket.TlsVersionPolicy;
import com.miaad.iso8583TCPSocket.TransportMode;

import java.io.IOException;
import java.net.Socket;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.net.ssl.KeyManager;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.X509KeyManager;

final class TlsSockets {
    private TlsSockets() {}

    static void requireSupportedAndroidVersion() throws SSLHandshakeException {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            throw new SSLHandshakeException("TLS and mTLS require Android API 24 or newer");
        }
    }

    static SSLSocket layer(Socket tcp, IsoConfig config) throws IOException {
        requireSupportedAndroidVersion();
        SSLSocket tls = null;
        try {
            KeyManager[] keys = null;
            if (config.getTransport() == TransportMode.MTLS) {
                X509KeyManager manager = config.getClientIdentityProvider().createKeyManager();
                if (manager == null) throw new SSLHandshakeException("Client identity is unavailable");
                keys = new KeyManager[] { manager };
            }
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(keys, null, null);
            tls = (SSLSocket) context.getSocketFactory().createSocket(
                    tcp, config.getHost(), config.getPort(), true);
            tls.setUseClientMode(true);
            List<String> supported = Arrays.asList(tls.getSupportedProtocols());
            List<String> enabled = new ArrayList<>();
            TlsVersionPolicy policy = config.getTlsVersionPolicy();
            if (policy != TlsVersionPolicy.TLS_1_2_ONLY && supported.contains("TLSv1.3")) {
                enabled.add("TLSv1.3");
            }
            if (policy != TlsVersionPolicy.TLS_1_3_ONLY && supported.contains("TLSv1.2")) {
                enabled.add("TLSv1.2");
            }
            if (enabled.isEmpty()) throw new SSLHandshakeException("Unsupported TLS policy: " + policy);
            SSLParameters parameters = tls.getSSLParameters();
            parameters.setProtocols(enabled.toArray(new String[0]));
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
                throw new SSLHandshakeException("TLS and mTLS require Android API 24 or newer");
            }
            parameters.setEndpointIdentificationAlgorithm("HTTPS");
            tls.setSSLParameters(parameters);
            tls.setSoTimeout(config.getHandshakeTimeoutMs());
            return tls;
        } catch (GeneralSecurityException | IOException | RuntimeException e) {
            if (tls != null) {
                try { tls.close(); } catch (IOException ignored) {}
            }
            if (e instanceof IOException) throw (IOException) e;
            SSLHandshakeException failure = new SSLHandshakeException("TLS setup failed");
            failure.initCause(e);
            throw failure;
        }
    }

    static void handshake(SSLSocket tls, IsoConfig config) throws IOException {
        tls.startHandshake();
        if (config.getTransport() == TransportMode.MTLS
                && tls.getSession().getLocalCertificates() == null) {
            throw new SSLHandshakeException("Server did not authenticate the client certificate");
        }
        tls.setSoTimeout(config.getReadTimeoutMs());
    }
}
