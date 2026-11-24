/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.examples.casestudies.gro;

import simbiotics.core.model.Model;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.behaviour.metabolism._testing.ConstantCapsularGrowth;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.exporters.cell_sampler.CellOrientationExporter;
import simbiotics.library.exporters.imaging.GeometryImageExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.CellNumber;
import simbiotics.library.exporters.sampler.samples.ExecutionTime;
import simbiotics.library.exporters.sampler.samples.WorldTime;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.structures.Pair;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.Constants;
import simbiotics.utils.orientation.Axis;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Study_gro_Neutralism extends Model {
    public static void main(String[] args){
        initialise(Study_gro_Neutralism.class);
    }

    public static double world_x = 500;
    public static double world_y = 25;
    public static double world_z = 500;
    public static double friction_constant = 0.5;
    public static double gravity_constant = 0.5;
    public static double growth_rate = 0.1;
    public static double time_step = 0.025;
    public static double length = 3.0;
    public static double sample_time = 1.0;
    public static double image_time = 25.0;

    public void build(){

        Constants.defineConstant("TIME_STEP", time_step);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        Constants.defineConstant("SPRING_OFFSET", 0.1);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 50.0);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new CollisionsCapsular(length * 7), new AngularBonds(4), new Interactions(), new Friction(friction_constant), new Gravity(gravity_constant)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // CELL BODY
        double radius = 0.5;
        defineMorphology(new BacillusMorphology(length, radius), "rod");
       // rod_body.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        //rod_body.addGeometry(sphere, new Double[]{length, 0.0, 0.0});

        // GROWTH
        ConstantCapsularGrowth growth = new ConstantCapsularGrowth(growth_rate);
        defineCellBehaviour(growth, "growth");
        defineCellBehaviour(new Mitosis(), "mitosis");

        // SPECIES DEFINITIONS
        defineCellSpecies(new CellSpecies("rod_species", new Color(132, 141, 220, 255), "rod", "growth", "mitosis"));
        defineCellSpecies(new CellSpecies("rod_species2", new Color(220, 216, 146, 255), "rod", "growth", "mitosis"));

        defineInitialCondition(new InitialPopulation("rod_species", 40), "initial1");
        defineInitialCondition(new InitialPopulation("rod_species2", 40), "initial2");
        // CELL POSITIONS
       // defineCellAtPosition("rod_species", new double[]{0.0, -(world_y / 2) + radius, 10});
       // defineCellAtPosition("rod_species2", new double[]{0.0, -(world_y / 2) + radius, -10});

        defineExporter(new CellOrientationExporter(image_time), "orientation");
        defineExporter(new GeometryImageExporter(image_time), "geometry_image");
        defineSchedule(new ExportPeriodically(sample_time));

        Sampler sampler = new Sampler(sample_time);
        sampler.addSample(new WorldTime(), "time");
        sampler.addSample(new ExecutionTime(), "exec_time");
        sampler.addSample(new CellNumber("rod_species"), "rod_species");
        sampler.addSample(new CellNumber("rod_species2"), "rod_species2");
        defineExporter(sampler, "sampler");

        // CAMERA
      /*  Camera camera = new Camera("/home/jonny/desktop/dental_study/swimming.avi", 1);
        camera.setFrameRate(15);
        defineDevice(camera, "camera");*/

    }

    int x = 0;
    public void prestep(){
        if(x++ == 0){
            World.pause(0);
            /*try{
               // ParameterTemplateGenerator.writeParameterTemplate(this);
            }catch(IllegalAccessException e){
                e.printStackTrace();
            }*/
        }
    }
}
