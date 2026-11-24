package simbiotics.library.initial_conditions;

import simbiotics.plugs.interfaces.iInitialCondition;
import simbiotics.core.model.World;
import simbiotics.loader.CellLoader;
import simbiotics.utils.annotations.DomainBinding;
import simbiotics.utils.tools.model_encoding.CellEncoding;
import simbiotics.utils.tools.model_encoding.PopulationEncoding;
import simbiotics.plugs.interfaces.iEncoding;

/**
 * Created by jonny on 09/11/17.
 */
public class InitialPopulationFromImage extends InitialCondition {

    @DomainBinding(target="species")
    public String species_id = "";
    public String image_file = "";
    public boolean rods = false;

    public InitialPopulationFromImage(){
        super("initial_population_image");
    }
    public InitialPopulationFromImage(String species_id, String image_file){
        this();
        this.species_id = species_id;
        this.image_file = image_file;
    }
    public InitialPopulationFromImage(String species_id, String image_file, boolean rods){
        this();
        this.species_id = species_id;
        this.image_file = image_file;
        this.rods = rods;
    }

    @Override
    public void run(World world){;
        PopulationEncoding population = CellLoader.generatePopulation(image_file, rods);
        for(iEncoding encoding : population.getInstances().values()){
            if(encoding instanceof CellEncoding){
                CellEncoding cell_encoding = (CellEncoding) encoding;
                world.spawnCell(species_id, cell_encoding);
            }
        }
    }

    @Override
    public iInitialCondition getCopy(){
        InitialPopulationFromImage initial = new InitialPopulationFromImage(species_id, image_file, rods);
        initial.initial_condition_id = initial_condition_id;
        initial.initial_condition_key = initial_condition_key;
        initial.rods = rods;
        initial.image_file = image_file;
        initial.species_id = species_id;
        return initial;
    }
}
