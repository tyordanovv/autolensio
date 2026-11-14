package com.autolendio.autolendio_analytics.domain.port.in.auth;

import com.autolendio.autolendio_analytics.application.dto.auth.GoogleRegisterCommand;
import com.autolendio.autolendio_analytics.domain.model.auth.AuthResult;
import com.autolendio.autolendio_analytics.domain.model.auth.GoogleSignInResult;

public interface GoogleSignInUseCase {

    /** Signs in the account behind a Google ID token, or says registration must be completed. */
    GoogleSignInResult signIn(String idToken);

    /** Creates a verified account from the signup token plus the registration form's fields. */
    AuthResult register(GoogleRegisterCommand command);
}
