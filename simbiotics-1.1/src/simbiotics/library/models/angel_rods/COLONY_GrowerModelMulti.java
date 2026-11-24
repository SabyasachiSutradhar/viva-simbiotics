/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.angel_rods;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.metabolism._testing.ConstantCapsularGrowth;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.devices.biofilm_height.HeightProfiler;
import simbiotics.library.devices.chemicals.grid_samples.iGridSample;
import simbiotics.library.devices.chemicals.grid_samples.xGridPressure;
import simbiotics.library.devices.chemicals.GridSampler;
import simbiotics.library.exporters.imaging.GeometryImageExporter;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.forces.CollisionsCapsular;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.Gravity;
import simbiotics.library.physics.forces.Interactions;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StaticField;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.utils.files.FileManager;
import simbiotics.core.engine.Constants;
import simbiotics.library.structures.Pair;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class COLONY_GrowerModelMulti extends Model {
    public static void main(String[] args){
        initialise(COLONY_GrowerModelMulti.class);
    }

    double world_x = 300;
    double world_y = 30;
    double world_z = 300;

    boolean _3D = false;

    public void build(){

        // VARIABLES
        SimbioticsConfig.results_dir = "/home/jonny/project/biofilm/results/colony_examples/4/";
        boolean export_data = true;
        double gravity_constant = 0.1;
        double friction_constant = 0.1;
        double cell_diameter = 1.0;
        double cell_length = 1.0;
        double cell_growth_rate = 0.1;
        Constants.defineConstant("TIME_STEP", 0.01);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        Constants.defineConstant("SPRING_OFFSET", 0.1);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 50.0);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(
                _3D ? new StandardPhysics(new CollisionsCapsular(cell_length * 7), new Interactions(), new Friction(friction_constant), new Gravity(gravity_constant))
                :  new StandardPhysics2D(new Pair(Axis.Y, 0.0), new CollisionsCapsular(cell_length * 7), new Interactions(), new Friction(friction_constant), new Gravity(gravity_constant))
        );

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StaticField(5));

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
        defineCellSpecies(new CellSpecies("rod_species2", new Color(220, 108, 93, 255), rod_body, "growth"));
        defineCellSpecies(new CellSpecies("rod_species3", new Color(192, 127, 220, 255), rod_body, "growth"));

        // CELL POSITIONS
        defineCellAtPosition("rod_species", new double[]{50.0, -(world_y/2) + (cell_diameter/2), 20.0});
        defineCellAtPosition("rod_species2", new double[]{-20.0, -(world_y/2) + (cell_diameter/2), 50.0});
        defineCellAtPosition("rod_species3", new double[]{-30.0, -(world_y/2) + (cell_diameter/2), -30.0});

        // define the height measuring device
        HeightProfiler profiler = new HeightProfiler(1, 1);
        //defineDevice(profiler, "height_profiler");


        //defineDrawer(new BacteriaPressureDrawer("rod_species", 25));
        // define the height exporters
        if(export_data){
            defineExporter(new GeometryImageExporter(10), "geometry_image");
           // defineExporter(new HeightExporter(1), "height_data");
           // defineExporter(new HeightMapExporter(10), "height_map");


            GridSampler pressure_capturer = new GridSampler(10);
            iGridSample pressure = new xGridPressure();
            pressure_capturer.forceResolution(new double[]{10, 10, 10});
            pressure_capturer.setFrameAxis(Axis.Y);
            pressure_capturer.addSample(pressure);
            pressure_capturer.includeExporterName(false);
            defineExporter(pressure_capturer, "pressure");
        }

        //Camera camera = new Camera(SimbioticsConfig.results_dir+"colony_pressure.avi", 20);
        //camera.setFrameRate(40);
        //defineDevice(camera, "camera");

    }

    int x = 0;
    public void prestep(){
        if(x++ == 0){
            World.pause(15000);
            FileManager.saveModelFile(getClass());
        }

        if(World.getInstance().getWorldTime() >= 1200)
            Simbiotics.saveAndExit();
    }
}
