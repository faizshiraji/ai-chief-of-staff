package com.stardust.assistant.connector.exchange;

import microsoft.exchange.webservices.data.credential.ExchangeCredentials;
import microsoft.exchange.webservices.data.credential.WebCredentials;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class ExchangeAuthHelper {

    private ExchangeAuthHelper() {}

    static URI buildEwsUrl(ExchangeSettings settings) throws Exception {
        String server = settings.getExchangeServer();
        if (server == null || server.isBlank()) {
            return null;
        }
        String url = server.trim();
        if (!url.startsWith("http")) {
            url = "https://" + url + "/EWS/Exchange.asmx";
        } else if (!url.toLowerCase().contains("/ews/")) {
            url = url.replaceAll("/+$", "") + "/EWS/Exchange.asmx";
        }
        return new URI(url);
    }

    static List<CredentialAttempt> credentialAttempts(ExchangeSettings settings) {
        String password = settings.getPassword();
        String email = settings.getEmail() != null ? settings.getEmail().trim() : "";
        String username = settings.loginUsername() != null ? settings.loginUsername().trim() : email;
        String domain = settings.getDomain() != null ? settings.getDomain().trim() : "";

        Set<CredentialAttempt> attempts = new LinkedHashSet<>();

        if (!domain.isBlank()) {
            String userOnly = stripDomain(username);
            attempts.add(new CredentialAttempt(userOnly, password, domain, domain + "\\" + userOnly));
            attempts.add(new CredentialAttempt(username, password, domain, email));
        }

        if (email.contains("@")) {
            for (String netbios : guessNetbiosVariants(email)) {
                String userOnly = stripDomain(username);
                attempts.add(new CredentialAttempt(userOnly, password, netbios, netbios + "\\" + userOnly));
                attempts.add(new CredentialAttempt(email, password, netbios, email + "@" + netbios));
            }
            attempts.add(new CredentialAttempt(email, password, null, email));
        }

        attempts.add(new CredentialAttempt(username, password, null, username));

        return new ArrayList<>(attempts);
    }

    static List<String> imapUsernameVariants(ExchangeSettings settings) {
        Set<String> variants = new LinkedHashSet<>();
        String email = settings.getEmail() != null ? settings.getEmail().trim() : "";
        String username = settings.loginUsername() != null ? settings.loginUsername().trim() : email;
        String domain = settings.getDomain() != null ? settings.getDomain().trim() : "";

        variants.add(username);
        if (!email.isBlank()) variants.add(email);

        if (!domain.isBlank()) {
            variants.add(domain + "\\" + stripDomain(username));
        }
        if (email.contains("@")) {
            for (String netbios : guessNetbiosVariants(email)) {
                variants.add(netbios + "\\" + stripDomain(username));
            }
        }

        return new ArrayList<>(variants);
    }

    static ExchangeCredentials toWebCredentials(CredentialAttempt attempt) {
        if (attempt.domain() != null && !attempt.domain().isBlank()) {
            return new WebCredentials(attempt.username(), attempt.password(), attempt.domain());
        }
        return new WebCredentials(attempt.username(), attempt.password());
    }

    static String formatError(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String msg = root.getMessage();
        if (msg == null || msg.isBlank() || msg.equals("imaps") || msg.equals("imap")) {
            msg = e.getClass().getSimpleName();
        }
        if (msg.contains("401") || msg.toLowerCase().contains("unauthorized")) {
            return msg + " — check username, password, and domain. Re-save your mailbox password in Connections.";
        }
        return msg;
    }

    private static String stripDomain(String username) {
        if (username == null) return "";
        int idx = username.indexOf('\\');
        return idx >= 0 ? username.substring(idx + 1) : username;
    }

    private static List<String> guessNetbiosVariants(String email) {
        List<String> variants = new ArrayList<>();
        int at = email.indexOf('@');
        if (at < 0) return variants;
        String host = email.substring(at + 1);
        int dot = host.indexOf('.');
        String part = dot > 0 ? host.substring(0, dot) : host;
        variants.add(part.toUpperCase());
        variants.add(part.toUpperCase().replace("-", ""));
        return variants;
    }

    record CredentialAttempt(String username, String password, String domain, String label) {}
}
