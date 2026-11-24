package simbiotics.library.initial_conditions;

import simbiotics.plugs.interfaces.iInitialCondition;
import simbiotics.core.model.World;

/**
 * Created by jonny on 09/11/17.
 */
public class InitialPopulationInArea extends InitialCondition {

    public String species_id = "";
    public int population = 0;
    public double position_x = 0;
    public double position_y = 0;
    public double position_z = 0;
    public double area_x = 0;
    public double area_y = 0;
    public double area_z = 0;

    public InitialPopulationInArea(){
        super("initial_population_in_area");
    }
    public InitialPopulationInArea(String species_id, int population, double[] position, double[] area){
        this();
        this.species_id = species_id;
        this.population = population;
        this.position_x = position[0];
        this.position_y = position[1];
        this.position_z = position[2];
        this.area_x = area[0];
        this.area_y = area[1];
        this.area_z = area[2];
    }

    @Override
    public void run(World world){
        for(int i = 0; i < population; i++)
            world.spawnCell(species_id, world.generateRandomFreePositionWithin(getPosition(), getArea()), true);
    }

    @Override
    public iInitialCondition getCopy(){
        InitialPopulationInArea initial = new InitialPopulationInArea(species_id, population, getPosition(), getArea());
        initial.initial_condition_id = initial_condition_id;
        initial.initial_condition_key = initial_condition_key;
        return initial;
    }

    public double[] getPosition(){
        return new double[]{position_x, position_y, position_z};
    }

    public double[] getArea(){
        return new double[]{area_x, area_y, area_z};
    }
}
