package simbiotics.library.initial_conditions;

import simbiotics.core.model.World;
import simbiotics.loader.MicroscopyLoader;
import simbiotics.plugs.interfaces.iInitialCondition;

/**
 * Created by jonny on 09/11/17.
 */
public class InitialPopulationFromMicroscopyImage extends InitialCondition {

    public String image_file = "";
    public double area_x = 0;
    public double area_y = 0;
    public double area_z = 0;
    public double image_x = 0;
    public double image_y = 0;
    public double image_z = 0;

    public InitialPopulationFromMicroscopyImage(){
        super("initial_population_microscopy_image");
    }
    public InitialPopulationFromMicroscopyImage(String image_file){
        this();
        this.image_file = image_file;
    }
    public InitialPopulationFromMicroscopyImage(String image_file, double image_x, double image_y, double image_z, double area_x, double area_y, double area_z){
        this();
        this.image_file = image_file;
        this.image_x = image_x;
        this.image_y = image_y;
        this.image_z = image_z;
        this.area_x = area_x;
        this.area_y = area_y;
        this.area_z = area_z;
    }

    @Override
    public void run(World world){;
        world.getModel().definePopulation(MicroscopyLoader.generatePopulation(image_file, new double[]{image_x, image_y, image_z}, new double[]{area_x, area_y, area_z}));
    }

    @Override
    public iInitialCondition getCopy(){
        InitialPopulationFromMicroscopyImage initial = new InitialPopulationFromMicroscopyImage(image_file);
        initial.initial_condition_id = initial_condition_id;
        initial.initial_condition_key = initial_condition_key;
        initial.area_x = area_x;
        initial.area_y = area_y;
        initial.area_z = area_z;
        initial.image_x = image_x;
        initial.image_y = image_y;
        initial.image_z = image_z;
        return initial;
    }
}
