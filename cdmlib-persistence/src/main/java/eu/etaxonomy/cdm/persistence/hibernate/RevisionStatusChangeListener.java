/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.persistence.hibernate;

import java.time.ZonedDateTime;
import java.util.Objects;
import java.util.UUID;

import org.hibernate.event.spi.PreInsertEvent;
import org.hibernate.event.spi.PreInsertEventListener;
import org.hibernate.event.spi.PreUpdateEvent;
import org.hibernate.event.spi.PreUpdateEventListener;

import eu.etaxonomy.cdm.model.common.CdmBase;
import eu.etaxonomy.cdm.model.common.RevisionStatus;
import eu.etaxonomy.cdm.model.common.RevisionStatusInfo;
import eu.etaxonomy.cdm.model.taxon.Taxon;

/**
 * Sets {@link RevisionStatusInfo#getChanged()} to the current {@link ZonedDateTime}
 * whenever the revision status of a {@link Taxon} is inserted or actually changed
 * in the database. Unrelated taxon updates do not touch {@code changed}.
 * <p>
 * If only {@code changed} was modified but the status term is unchanged (e.g. UI
 * edit then revert), the previous {@code changed} value is restored so no new
 * timestamp is persisted.
 *
 * @see #11040
 * @author muellera
 * @since 09.10.2026
 */
public class RevisionStatusChangeListener
        implements PreInsertEventListener, PreUpdateEventListener {

    private static final String REVISION_STATUS_PROPERTY = "revisionStatus";

    @Override
    public boolean onPreInsert(PreInsertEvent event) {
        if (!(event.getEntity() instanceof Taxon)) {
            return false;
        }
        int index = indexOf(event.getPersister().getPropertyNames(), REVISION_STATUS_PROPERTY);
        if (index < 0) {
            return false;
        }
        RevisionStatusInfo info = (RevisionStatusInfo) event.getState()[index];
        if (info != null && info.getStatus() != null) {
            stampChanged(info, event.getState(), index, (Taxon) event.getEntity());
        }
        return false;
    }

    @Override
    public boolean onPreUpdate(PreUpdateEvent event) {
        if (!(event.getEntity() instanceof Taxon)) {
            return false;
        }
        int index = indexOf(event.getPersister().getPropertyNames(), REVISION_STATUS_PROPERTY);
        if (index < 0) {
            return false;
        }
        RevisionStatusInfo newInfo = (RevisionStatusInfo) event.getState()[index];
        RevisionStatusInfo oldInfo = event.getOldState() == null ? null
                : (RevisionStatusInfo) event.getOldState()[index];

        if (!isStatusDirty(oldInfo, newInfo)) {
            // Status term unchanged → keep persisted changed (ignore UI-only edits).
            restoreChanged(oldInfo, newInfo, event.getState(), index, (Taxon) event.getEntity());
            return false;
        }
        if (newInfo == null || newInfo.getStatus() == null) {
            return false;
        }

        stampChanged(newInfo, event.getState(), index, (Taxon) event.getEntity());
        return false;
    }

    private static void stampChanged(RevisionStatusInfo info, Object[] state, int index, Taxon taxon) {
        ZonedDateTime now = ZonedDateTime.now();
        info.setChanged(now);
        state[index] = info;
        RevisionStatusInfo entityInfo = taxon.getRevisionStatus();
        if (entityInfo != null) {
            entityInfo.setChanged(now);
        }
    }

    private static void restoreChanged(RevisionStatusInfo oldInfo, RevisionStatusInfo newInfo,
            Object[] state, int index, Taxon taxon) {
        if (oldInfo == null || newInfo == null) {
            return;
        }
        ZonedDateTime oldChanged = oldInfo.getChanged();
        if (Objects.equals(oldChanged, newInfo.getChanged())) {
            return;
        }
        newInfo.setChanged(oldChanged);
        state[index] = newInfo;
        RevisionStatusInfo entityInfo = taxon.getRevisionStatus();
        if (entityInfo != null) {
            entityInfo.setChanged(oldChanged);
        }
    }

    private static boolean isStatusDirty(RevisionStatusInfo oldInfo, RevisionStatusInfo newInfo) {
        return !Objects.equals(statusUuid(oldInfo), statusUuid(newInfo));
    }

    private static UUID statusUuid(RevisionStatusInfo info) {
        if (info == null || info.getStatus() == null) {
            return null;
        }
        RevisionStatus status = CdmBase.deproxy(info.getStatus(), RevisionStatus.class);
        return status.getUuid();
    }

    private static int indexOf(String[] propertyNames, String propertyName) {
        for (int i = 0; i < propertyNames.length; i++) {
            if (propertyName.equals(propertyNames[i])) {
                return i;
            }
        }
        return -1;
    }
}
