/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.angel_rods.gui_work;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.drawers.*;
import simbiotics.visualisation.graphics.render.BasicGUI;
import simbiotics.library.behaviour.metabolism._testing.ConstantCapsularGrowth;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.devices.biofilm_height.HeightProfiler;
import simbiotics.library.exporters.biofilm.height.HeightExporter;
import simbiotics.library.exporters.biofilm.height.HeightMapExporter;
import simbiotics.library.exporters.imaging.GeometryImageExporter;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.forces.CollisionsCompleteFixed;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.Gravity;
import simbiotics.library.physics.forces.Interactions;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.utils.files.FileManager;
import simbiotics.utils.files.ParameterTemplateGenerator;
import simbiotics.core.engine.Constants;

import java.awt.*;
import java.io.IOException;

/**
 * Created by jonny on 14/07/15.
 */
public class RodCol_GUIWork extends Model {
    public static void main(String[] args){
        try{
            ParameterTemplateGenerator.writeParameterTemplate(RodCol_GUIWork.class);
        }catch(IllegalAccessException e){
            e.printStackTrace();
        }
        initialise(RodCol_GUIWork.class);
    }
    public double world_x = 300;
    public double world_y = 30;
    public double world_z = 300;

    public boolean export_data = true;
    public boolean parallel = false;
    public double gravity_constant = 5;
    public double friction_constant = 10.0;
    public double cell_diameter = 1.0;
    public double cell_length = 1.0;
    public double cell_growth_rate = 0.1;

    public double collision_force_constant = 100;
    public int colour_factor = 2;

    public double time_step = 0.01;
    public double sample_image_rate = 10.0;
    public double sample_rate = 1.0;

    public int verlet_update = 5;

    public void build(){

        // VARIABLES
        //SimbioticsConfig.results_dir = "/home/jonny/university/casestudies/colony/prototype2/test2/";
        //SimbioticsConfig.gui = true;
        Constants.defineConstant("TIME_STEP", time_step);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        Constants.defineConstant("SPRING_OFFSET", 0.1);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", collision_force_constant);
        SimbioticsConfig.verlet_update = verlet_update;
        SimbioticsConfig.parallel = parallel;

        
        defineGUIFrameBuilder("pressure_gui", new BasicGUI());

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new CollisionsCompleteFixed(cell_length * 7), new Interactions(), new Friction(friction_constant), new Gravity(gravity_constant)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // CELL BODY
        BacillusMorphology rod_body = new BacillusMorphology();
        Sphere sphere = new Sphere(cell_diameter);
        rod_body.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        rod_body.addGeometry(sphere, new Double[]{cell_length, 0.0, 0.0});

        // GROWTH
        ConstantCapsularGrowth growth = new ConstantCapsularGrowth(cell_growth_rate);
        defineCellBehaviour(growth, "growth");

        // SPECIES DEFINITIONS
        defineCellSpecies(new CellSpecies("rod_species", new Color(119, 140, 220, 255), rod_body, "growth"));

        // CELL POSITIONS
        defineCellAtPosition("rod_species", new double[]{0.0, -(world_y/2) + (cell_diameter/2), 0.0});

        // define the height measuring device
        HeightProfiler profiler = new HeightProfiler(1, 1);
        defineDevice(profiler, "height_profiler");

        // define the height exporters
        if(export_data){
            defineExporter(new GeometryImageExporter(sample_image_rate), "geometry_image");
            defineExporter(new HeightExporter(sample_rate), "height_data");
            defineExporter(new HeightMapExporter(sample_image_rate), "height_map");
        }

        defineDrawer("pressure_gui", new BacteriaPressureDrawer("rod_species", colour_factor));

    }

    int x = 0;
    public void prestep(){
        if(x++ == 0){
            World.pause(0);
            try{
                FileManager.copyFile("/home/jonny/project/biofilm/data/RodCol_PrototypeParams_params.txt", SimbioticsConfig.results_dir+"RodCol_PrototypeParams_params.txt");
            }catch(IOException e){
                e.printStackTrace();
            }
        }

        if(World.getInstance().getWorldTime() >= 1200)
            Simbiotics.saveAndExit();
    }
}
