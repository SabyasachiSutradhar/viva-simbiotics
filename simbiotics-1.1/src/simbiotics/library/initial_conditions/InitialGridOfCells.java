package simbiotics.library.initial_conditions;

import simbiotics.plugs.interfaces.iInitialCondition;
import simbiotics.core.model.World;
import simbiotics.library.models.igem.Area;
import simbiotics.library.models.igem.Spacing;

/**
 * Created by jonny on 09/11/17.
 */
public class InitialGridOfCells extends InitialCondition {

    public String species_id = "";
    public Area area = null;
    public Spacing spacing = null;
    public double pos_x = 0;
    public double pos_y = 0;
    public double pos_z = 0;
    public double area_x = 0;
    public double area_y = 0;
    public double area_z = 0;
    public double spacing_x = 0;
    public double spacing_y = 0;
    public double spacing_z = 0;

    public InitialGridOfCells(){
        super("initial_grid_of_cells");
    }
    public InitialGridOfCells(String species_id, Area area, Spacing spacing){
        this();
        this.species_id = species_id;
        this.area = area;
        this.spacing = spacing;
        if(area != null){
            this.pos_x = area.position[0];
            this.pos_y = area.position[1];
            this.pos_z = area.position[2];
            this.area_x = area.dimensions[0];
            this.area_y = area.dimensions[1];
            this.area_z = area.dimensions[2];
        }
        if(spacing != null){
            this.spacing_x = spacing.intervals[0];
            this.spacing_y = spacing.intervals[1];
            this.spacing_z = spacing.intervals[2];
        }
    }
    public InitialGridOfCells(String species_id,
                              double pos_x, double pos_y, double pos_z,
                              double area_x, double area_y, double area_z,
                              double spacing_x, double spacing_y, double spacing_z
    ){
        this();
        this.species_id = species_id;
        this.pos_x = pos_x;
        this.pos_y = pos_y;
        this.pos_z = pos_z;
        this.area_x = area_x;
        this.area_y = area_y;
        this.area_z = area_z;
        this.spacing_x = spacing_x;
        this.spacing_y = spacing_y;
        this.spacing_z = spacing_z;
    }

    public void run(World world){
        double[] mins = new double[]{pos_x - (area_x/2), pos_y - (area_y/2), pos_z - (area_z/2)};
        double[] maxs = new double[]{pos_x + (area_x/2), pos_y + (area_y/2), pos_z + (area_z/2)};

        for(double x = mins[0]; x <= maxs[0]; x += spacing_x){
            for(double y = mins[1]; y <= maxs[1]; y += spacing_y){
                for(double z = mins[2]; z <= maxs[2]; z += spacing_z){
                    double[] position = new double[]{x, y, z};
                    if(!World.getInstance().isInBounds(position))
                        continue;
                    world.spawnCell(species_id, position);
                }
            }
        }
    }

   /* @Override
    public void run(World world){
        double[] mins = area.getMins();
        double[] maxs = area.getMaxs();

        for(double x = mins[0]; x <= maxs[0]; x += spacing.intervals[0]){
            for(double y = mins[1]; y <= maxs[1]; y += spacing.intervals[1]){
                for(double z = mins[2]; z <= maxs[2]; z += spacing.intervals[2]){
                    double[] position = new double[]{x, y, z};
                    if(!World.getInstance().isInBounds(position))
                        continue;
                    world.spawnCell(species_id, position);
                }
            }
        }
    }*/

    @Override
    public iInitialCondition getCopy(){
        InitialGridOfCells intial = new InitialGridOfCells(species_id, area == null ? null : area.getCopy(), spacing == null ? null : spacing.getCopy());
        intial.initial_condition_id = initial_condition_id;
        intial.initial_condition_key = initial_condition_key;
        intial.pos_x = pos_x;
        intial.pos_y = pos_y;
        intial.pos_z = pos_z;
        intial.area_x = area_x;
        intial.area_y = area_y;
        intial.area_z = area_z;
        intial.spacing_x = spacing_x;
        intial.spacing_y = spacing_y;
        intial.spacing_z = spacing_z;
        return intial;
    }
}
