# Transport configuration

Use IsoConfig.Builder to select the transport. TCP is the default. TLS and
mutual TLS use the Blocking engine. The builder rejects secure transport with
NON_BLOCKING, conflicting legacy options, and mTLS without a client identity
provider before a connection is opened.

## TCP

Plain TCP preserves the existing defaults. The explicit transport call is optional.

```java
IsoConfig config = new IsoConfig.Builder("switch.example.com", 9000)
        .transport(TransportMode.TCP)
        .build();
```

## TLS 1.2 only

```java
IsoConfig config = new IsoConfig.Builder("switch.example.com", 9443)
        .transport(TransportMode.TLS)
        .tlsVersionPolicy(TlsVersionPolicy.TLS_1_2_ONLY)
        .build();
```

## TLS 1.3 only

```java
IsoConfig config = new IsoConfig.Builder("switch.example.com", 9443)
        .transport(TransportMode.TLS)
        .tlsVersionPolicy(TlsVersionPolicy.TLS_1_3_ONLY)
        .build();
```

## TLS 1.3 preferred, with TLS 1.2 allowed

Omitting tlsVersionPolicy gives the same policy. Existing useTls(true) callers
also get this policy. The provider negotiates the version in one handshake.

```java
IsoConfig config = new IsoConfig.Builder("switch.example.com", 9443)
        .transport(TransportMode.TLS)
        .tlsVersionPolicy(TlsVersionPolicy.TLS_1_3_PREFERRED)
        .build();
```

## Mutual TLS

The application or security SDK provides an X509KeyManager. It supplies the
client certificate chain and its corresponding key through JSSE. The key can
remain in Android Keystore when supported by the runtime. Configure the server
to request and validate the client certificate.

```java
ClientIdentityProvider identity = securitySdk::createClientKeyManager;
IsoConfig config = new IsoConfig.Builder("switch.example.com", 9443)
        .transport(TransportMode.MTLS)
        .clientIdentityProvider(identity)
        .build();
```

The example opts into mTLS and uses the default version policy. To require a
specific version, add tlsVersionPolicy with TLS_1_3_ONLY or TLS_1_2_ONLY.

## Complete example

The caller supplies the identity provider and an already encoded ISO 8583
message. Run socket operations on a background thread in Android.

```java
import com.miaad.iso8583TCPSocket.ClientIdentityProvider;
import com.miaad.iso8583TCPSocket.ConnectionMode;
import com.miaad.iso8583TCPSocket.IsoClient;
import com.miaad.iso8583TCPSocket.IsoConfig;
import com.miaad.iso8583TCPSocket.IsoResponse;
import com.miaad.iso8583TCPSocket.TlsVersionPolicy;
import com.miaad.iso8583TCPSocket.TransportMode;
import java.io.IOException;
import java.nio.ByteOrder;

public final class SwitchExample {
    public static IsoResponse exchange(
            String host, int port, ClientIdentityProvider identity, byte[] request)
            throws IOException {
        IsoConfig config = new IsoConfig.Builder(host, port)
                .connectionMode(ConnectionMode.BLOCKING)
                .transport(TransportMode.MTLS)
                .tlsVersionPolicy(TlsVersionPolicy.TLS_1_3_PREFERRED)
                .clientIdentityProvider(identity)
                .connectTimeout(5000)
                .handshakeTimeout(10000)
                .readTimeout(15000)
                .autoCloseAfterResponse(false)
                .build();

        IsoClient client = new IsoClient(config, 2, ByteOrder.BIG_ENDIAN);
        try {
            client.connect();
            return client.sendAndReceive(request);
        } finally {
            client.close();
        }
    }
}
```

## Trust and runtime requirements

- The runtime validates the server certificate chain using its default trust configuration. The DNS name or IP passed to the builder must match the server certificate identity.
- TLS 1.3 availability depends on the provider. Android's default provider supports it from API 29. TLS and mTLS require API 24 or newer for server endpoint identification. Plain TCP continues to support API 21 and above, including Android 6 (API 23).
- A strict version policy fails when the runtime or server cannot negotiate that version. A failed secure handshake closes the connection.
- The handshake timeout is a socket read timeout. The response read timeout applies after the handshake.
