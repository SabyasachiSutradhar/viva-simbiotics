package simbiotics.plugs.interfaces;

import simbiotics.core.boundaries.BoundaryData;

/**
 * Created by jonny on 12/11/17.
 */
public interface iSurfaceProperty {

    String getPropertyId();

    BoundaryData getCopy();

    void setPropertyId(String property_id);
}
