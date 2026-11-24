/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */


package simbiotics.library.models.angel_rods.friction;

import cx3dp.utilities.Matrix;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.exporters.physical_dynamics.VelocityExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.plugs.base.Sample;
import simbiotics.library.exporters.sampler.samples.WorldTime;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.boundaries.FrictionBoundary;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.core.engine.Constants;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class RodCol_Friction_Sphere extends Model {
    public static void main(String[] args){
        initialise(RodCol_Friction_Sphere.class);
    }

    double world_x = 100;
    double world_y = 25;
    double world_z = 100;

    public void build(){

        Constants.defineConstant("TIME_STEP", 0.01);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        Constants.defineConstant("SPRING_OFFSET", 0.1);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 50.0);
        Constants.defineConstant("COLLISION_ELASTICITY", 1.0);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);

        defineBoundary(Axis.Y, AxisFace.MIN, new FrictionBoundary());

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new CollisionsCapsular(6), new Interactions(), new FrictionHertzian(0), new Gravity(1.0)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // SPECIES DEFINITIONS
        defineCellSpecies(new CellSpecies("rod_species", new Color(70, 220, 15, 255), new Sphere(1.0)));

        // CELL POSITIONS
        defineCellAtPosition("rod_species", new double[]{0.0, 0.0, 0.0}, "c1");

        Sampler exporter = new Sampler(0.1);
        exporter.addSample(new WorldTime(), "time");
        exporter.addSample(new Sample() {
            @Override
            public double takeSample(){
                return Matrix.norm(getCell("c1").getGeometry().getVelocity());
            }

            @Override
            public String getID(){
                return "velocity";
            }
        });

        defineExporter(exporter, "samples");
        //defineExporter(new VACExporter(0.1), "vac");
        defineExporter(new VelocityExporter(0.1), "velocity");
        defineSchedule(new ExportPeriodically(1.0, true), "export_periodically");

    }

    int x = 0;
    public void prestep(){
        if(x++ == 0){
            //World.pause(2000);
            getCell("c1").getBody().applyForce(new double[]{20.0, 0.0, 0.0});
        }

    }
}
