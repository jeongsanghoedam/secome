package com.ssafy.secome.auth.infrastructure;

import java.util.Map;

class GoogleAttributes extends OAuthAttributes {

    GoogleAttributes(Map<String, Object> attributes) {
        super(attributes);
    }

    @Override
    String provider() {
        return "google";
    }

    @Override
    String oauthId() {
        return String.valueOf(attributes.get("sub"));
    }

    @Override
    String email() {
        return (String) attributes.get("email");
    }
}
