package simbiotics.plugs.base;

import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iCellSpecies;
import simbiotics.plugs.interfaces.iSpawner;
import simbiotics.core.model.World;
import simbiotics.utils.tools.model_encoding.CellEncoding;

/**
 * Created by jonny on 06/07/17.
 */
public class SpeciesSpawner implements iSpawner {
    @Override
    public iAgent spawnCell(iCellSpecies cell_species, double[] position){
        return spawnCell(cell_species, position, false);
    }
    public iAgent spawnCell(iCellSpecies cell_species, double[] position, boolean random_orientation){
        World world = World.getInstance();

        // generate the cell object at that position
        iAgent cell = cell_species.generateCell(position);

        world.addCell(cell);

        // generate a random initial velocity for the cell
        cell.getBody().setVelocity(world.generateInitialVelocity());

        // if the cell is on the list of tracked cells, store its name and track it
        String cell_name = world.cells_tracked.get(position);
        if(cell_name != null)
            world.installTrackedCell(cell_name, cell);

        // get the encoding information for the cell
        CellEncoding cell_encoding = (CellEncoding)world.cells_initial_encoding.get(position);
        if(cell_encoding != null)
            cell_encoding.decodeInto(cell);

       // if(random_orientation)
           // cell.getBody().rotate(null);

        return cell;
    }

    public iAgent spawnCell(iCellSpecies cell_species, CellEncoding encoding){
        World world = World.getInstance();

        double[] position = encoding.getData("position");

        if(World.getInstance().getPhysicsSolver().is2D())
            position[World.getInstance().getPhysicsSolver().getAxis().ordinal()] = World.getInstance().getPhysicsSolver().getPlane();

        // generate the cell object at that position
        iAgent cell = cell_species.generateCell(position);

        world.addCell(cell);

        // generate a random initial velocity for the cell
        //cell.getBody().setVelocity(world.generateInitialVelocity());

        // if the cell is on the list of tracked cells, store its name and track it
        String cell_name = world.cells_tracked.get(position);
        if(cell_name != null)
            world.installTrackedCell(cell_name, cell);

        encoding.decodeInto(cell);

        return cell;
    }
}
