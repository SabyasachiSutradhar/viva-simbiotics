/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.angel_rods;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.drawers.PressureValueDrawer;
import simbiotics.visualisation.graphics.drawers.ZStackDrawer;
import simbiotics.library.behaviour.metabolism._testing.ConstantCapsularGrowth;
import simbiotics.library.morphologies.CapsularBody;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.exporters.imaging.GeometryImageExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.plugs.base.Sample;
import simbiotics.library.physics.forces.*;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.core.model.Model;
import simbiotics.core.engine.Constants;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class RodCol_BasicModel_AverageY extends Model {
    public static void main(String[] args){
        initialise(RodCol_BasicModel_AverageY.class);
    }

    double world_x = 100;
    double world_y = 25;
    double world_z = 100;

    public void build(){

        Constants.defineConstant("TIME_STEP", 0.01);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        Constants.defineConstant("SPRING_OFFSET", 0.1);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 50.0);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new CollisionsCapsular(8), new AngularBonds(4), new Interactions(), new Friction(4), new Gravity(0.2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // CELL BODY
        double diameter = 1.0;
        Sphere sphere = new Sphere(diameter);
        BacillusMorphology rod_body = new BacillusMorphology();
        rod_body.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        rod_body.addGeometry(sphere, new Double[]{1.0, 0.0, 0.0});

        // GROWTH
        ConstantCapsularGrowth growth = new ConstantCapsularGrowth(0.1);
        defineCellBehaviour(growth, "growth");

        // SPECIES DEFINITIONS
        defineCellSpecies(new CellSpecies("rod_species", new Color(70, 220, 15, 255), rod_body, "growth"));

        // CELL POSITIONS
        defineCellAtPosition("rod_species", new double[]{0.0, -(world_y/2) + (diameter/2), 0.0});
        Sampler exporter = new Sampler(0.1);
        exporter.addSample(new Sample() {
            @Override
            public double takeSample(){
                double total_y = 0;
                double geometry_count = World.getInstance().getGeometryList().size();

                for(Geometry geometry : World.getInstance().getGeometryList())
                    total_y += geometry.getMassLocation()[1];

                return total_y / geometry_count;
            }

            @Override
            public String getID(){
                return "average_y";
            }
        });

        defineExporter(exporter, "samples");
        // CAMERA
      /*  Camera camera = new Camera("/home/jonny/desktop/dental_study/swimming.avi", 1);
        camera.setFrameRate(15);
        defineDevice(camera, "camera");*/

        defineDrawer(new ZStackDrawer());
        defineDrawer(new PressureValueDrawer());
    }


    int x = 0;
    public void prestep(){
        if(x++ == 0)
            World.pause(0);

        getCell("c1").getBody().applyForce(new double[]{0.01, 0.0, 0.0});
        CapsularBody body = (CapsularBody) getCell("c1").getBody();

        if(x == 25000){
            // get the population image exporter from the world
            GeometryImageExporter population_image_exporter = (GeometryImageExporter) World.getInstance().getExporter("geometry_image");

            // if no population image exporter has been defined - then create, define and initialise one
            if(population_image_exporter == null){
                population_image_exporter = new GeometryImageExporter(SimbioticsConfig.results_dir, 0, false);
                World.getInstance().installExporter(population_image_exporter, "geometry_image");
                population_image_exporter.init(World.getInstance().getModel());
            }

            // encode the population image
            population_image_exporter.encodeImage();

            // export
            population_image_exporter.finish();
            Simbiotics.saveAndExit();
        }
    }
}
