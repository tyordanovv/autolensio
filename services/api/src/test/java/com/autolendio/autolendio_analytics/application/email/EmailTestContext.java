package com.autolendio.autolendio_analytics.application.email;

final class EmailTestContext {

    static final String FRONTEND = "https://dashboard.autolensio.com";
    static final String SITE = "https://autolensio.com";
    static final String API = "https://api.autolensio.com";

    private EmailTestContext() {
    }

    static EmailContext ctx() {
        return new EmailContext("", FRONTEND, SITE, API, "", "", "");
    }

    static EmailContext withLogo(String logoUrl) {
        return new EmailContext(logoUrl, FRONTEND, SITE, API, "", "", "");
    }

    static EmailContext withLegal(String company, String eik, String address) {
        return new EmailContext("", FRONTEND, SITE, API, company, eik, address);
    }
}
