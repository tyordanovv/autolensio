package com.autolendio.autolendio_analytics.domain.exception.car;

import com.autolendio.autolendio_analytics.domain.exception.DomainException;

/**
 * A dealer storefront import is already scanning or importing for this account. Only one runs at a
 * time per dealer (the worker is a single-threaded executor shared by every dealer, so this also
 * guards against piling up concurrent scans of the same storefront).
 */
public class ImportAlreadyRunningException extends DomainException {

    public ImportAlreadyRunningException() {
        super("A storefront import is already running for this account. Retry once it finishes.");
    }
}
