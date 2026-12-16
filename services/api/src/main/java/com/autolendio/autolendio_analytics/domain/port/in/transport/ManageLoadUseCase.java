package com.autolendio.autolendio_analytics.domain.port.in.transport;

import com.autolendio.autolendio_analytics.application.dto.transport.LoadView;
import com.autolendio.autolendio_analytics.application.dto.transport.SaveLoadCommand;

import java.util.List;

/** A dealer's own loads ("Превоз" in the dealer app). Nothing here is reachable by a carrier account. */
public interface ManageLoadUseCase {

    /** Open loads first (soonest pickup first), then closed ones (most recently closed first). */
    List<LoadView> listMyLoads(String dealerId);

    LoadView createLoad(SaveLoadCommand command);

    LoadView updateLoad(Long loadId, SaveLoadCommand command);

    /** "Намерих превоз": hides the load from carriers, keeps it and its reveals. */
    LoadView closeLoad(Long loadId, String dealerId);

    void deleteLoad(Long loadId, String dealerId);
}
