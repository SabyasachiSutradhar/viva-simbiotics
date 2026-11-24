package simbiotics.plugs.interfaces;

import simbiotics.plugs.base.Geometry;

/**
 * Created by jonny on 05/07/17.
 */
public interface iCellSpecies {
    String getId();
    iAgent generateCell(double[] position);
    void addModule(iBehaviour module);
    Geometry getGeometry();
    String getType();
    iMorphology getMorphology();
}
