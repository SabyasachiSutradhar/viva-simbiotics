package simbiotics.library.initial_conditions;

import simbiotics.plugs.interfaces.iInitialCondition;
import simbiotics.core.model.World;

/**
 * Created by jonny on 09/11/17.
 */
public class InitialPopulation extends InitialCondition {

    public String species_id = "";
    public int population = 0;
    public boolean random_orientation = false;

    public InitialPopulation(){
        super("initial_population");
    }
    public InitialPopulation(String species_id, int population){
        this();
        this.species_id = species_id;
        this.population = population;
    }

    @Override
    public void run(World world){
        for(int i = 0; i < population; i++)
            world.spawnCell(species_id, world.generateRandomFreePosition(), random_orientation);
    }

    @Override
    public iInitialCondition getCopy(){
        InitialPopulation initial = new InitialPopulation(species_id, population);
        initial.initial_condition_id = initial_condition_key;
        initial.initial_condition_key = initial_condition_key;
        return initial;
    }
}
