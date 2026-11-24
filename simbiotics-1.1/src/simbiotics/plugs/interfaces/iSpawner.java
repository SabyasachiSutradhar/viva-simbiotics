package simbiotics.plugs.interfaces;

import simbiotics.utils.tools.model_encoding.CellEncoding;

/**
 * Created by jonny on 06/07/17.
 */
public interface iSpawner {

    iAgent spawnCell(iCellSpecies cell_species, double[] position);
    iAgent spawnCell(iCellSpecies cell_species, double[] position, boolean random_orientation);
    iAgent spawnCell(iCellSpecies cell_species, CellEncoding encoding);
}
