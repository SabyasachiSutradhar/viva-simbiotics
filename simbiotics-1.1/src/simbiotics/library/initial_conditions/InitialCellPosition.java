package simbiotics.library.initial_conditions;

import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iInitialCondition;
import simbiotics.core.model.World;

/**
 * Created by jonny on 09/11/17.
 */
public class InitialCellPosition extends InitialCondition {

    public String species_id = "";
    public String cell_name = "";
    public double position_x = 0;
    public double position_y = 0;
    public double position_z = 0;
    public boolean random_orientation = false;

    public InitialCellPosition(){
        super("initial_cell_position");
    }
    public InitialCellPosition(String species_id, double position_x, double position_y, double position_z){
        this();
        this.species_id = species_id;
        this.position_x = position_x;
        this.position_y = position_y;
        this.position_z = position_z;

    }
    public InitialCellPosition(String species_id, String cell_name, double position_x, double position_y, double position_z){
        this();
        this.species_id = species_id;
        this.position_x = position_x;
        this.position_y = position_y;
        this.position_z = position_z;
        this.cell_name = cell_name;
    }
    public InitialCellPosition(String species_id, double[] position_object){
        this();
        this.species_id = species_id;
        this.position_x = position_object[0];
        this.position_y = position_object[1];
        this.position_z = position_object[2];
    }

    @Override
    public void run(World world){
        iAgent cell = world.spawnCell(species_id, new double[]{position_x, position_y, position_z}, random_orientation);
        World.getInstance().tracked_cells.put(cell_name, cell);
    }

    @Override
    public iInitialCondition getCopy(){
        InitialCellPosition initial = new InitialCellPosition(species_id, position_x, position_y, position_z);
        initial.initial_condition_id = initial_condition_id;
        initial.initial_condition_key = initial_condition_key;
        initial.cell_name = cell_name;
        initial.random_orientation = random_orientation;
        return initial;
    }
}
