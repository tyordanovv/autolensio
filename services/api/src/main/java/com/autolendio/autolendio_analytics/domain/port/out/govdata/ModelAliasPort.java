package com.autolendio.autolendio_analytics.domain.port.out.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.RawModelKey;
import com.autolendio.autolendio_analytics.application.dto.govdata.RawModelVolume;
import com.autolendio.autolendio_analytics.domain.model.govdata.AliasStatus;
import com.autolendio.autolendio_analytics.domain.model.govdata.ModelAlias;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ModelAliasPort {

    Optional<ModelAlias> find(String makeRaw, String modelRaw);

    List<ModelAlias> findByStatuses(Collection<AliasStatus> statuses);

    /** Insert or overwrite by (makeRaw, modelRaw). */
    void saveAll(Collection<ModelAlias> aliases);

    /** Raw make/model pairs present in FIRST_REG flows that have no alias row at all. */
    List<RawModelKey> findRawModelsWithoutAlias();

    /**
     * Raw strings with their new+used FIRST_REG volume over the window, largest first, joined to their alias.
     *
     * @param status null for every status, including strings that have no alias row yet
     * @param query  case-insensitive substring on the raw make/model, or null
     */
    List<RawModelVolume> findWithVolume(AliasStatus status, String query, LocalDate fromMonth, LocalDate toMonth,
                                        int limit, int offset);
}
