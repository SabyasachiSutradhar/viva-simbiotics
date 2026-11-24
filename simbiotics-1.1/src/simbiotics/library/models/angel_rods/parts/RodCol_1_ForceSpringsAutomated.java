/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.angel_rods.parts;

import cx3dp.utilities.Matrix;
import simbiotics.core.objects.BindingSite;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.boundaries.BoundaryData;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.behaviour.metabolism._testing.ConstantCapsularGrowth;
import simbiotics.library.morphologies.CapsularBody;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.exporters.physical_dynamics.MSDExporter;
import simbiotics.library.exporters.physical_dynamics.VACExporter;
import simbiotics.library.exporters.physical_dynamics.VelocityExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.plugs.base.Sample;
import simbiotics.library.boundaries.SolidBoundary;
import simbiotics.library.physics.forces.CollisionsCapsular;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.Gravity;
import simbiotics.library.physics.forces.Interactions;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.core.model.Model;
import simbiotics.core.engine.Constants;
import simbiotics.library.structures.Pair;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class RodCol_1_ForceSpringsAutomated extends Model {
    public static void main(String[] args){
        initialise(RodCol_1_ForceSpringsAutomated.class);
    }

    double world_x = 10000;
    double world_y = 25;
    double world_z = 100;

    public void build(){

        Constants.defineConstant("TIME_STEP", 0.01);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        Constants.defineConstant("SPRING_OFFSET", 0.1);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 50.0);

        SimbioticsConfig.results_dir = "/home/jonny/project/sim_data/angel/single_cell/force1_friction10_k0p2_r100_5springs/";

        // define the boundary conditions
        defineBoundary(Axis.Y, AxisFace.MIN, new SolidBoundary(new BoundaryData(new Pair("structures", new String[]{"environmental_structure"}))));

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new CollisionsCapsular(6), new Interactions(), new Friction(10), new Gravity(1.0)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        defineBindingSite(new BindingSite("adhesin"));
        defineInteraction(new SpecificInteraction("interaction", new Pair("adhesin", "environmental_structure"), new SpringMechanism(0.2, 100)));
        CellAdhesion adhesion = new CellAdhesion("adhesin");
        adhesion.max_surface_bonds = 5;
        defineCellBehaviour(adhesion, "aggregation", "aggregate");

        // CELL BODY
        double diameter = 1.0;
        Sphere sphere = new Sphere(diameter);
        sphere.setDensityByTargetMass(1.0);
        BacillusMorphology rod_body = new BacillusMorphology();
        rod_body.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        rod_body.addGeometry(sphere, new Double[]{1.0, 0.0, 0.0});

        // GROWTH
        ConstantCapsularGrowth growth = new ConstantCapsularGrowth(0.015);
        defineCellBehaviour(growth, "growth");

        // SPECIES DEFINITIONS
        defineCellSpecies(new CellSpecies("rod_species", new Color(70, 220, 15, 255), rod_body, "aggregate"));

        // CELL POSITIONS
        defineCellAtPosition("rod_species", new double[]{0.0, -(world_y/2) + (diameter/2) - 0.01, 0.0}, "c1");
       // defineCellAtPosition("rod_species", new double[]{0.0, 0.0, 0.0}, "c1");

        Sampler exporter = new Sampler(0.1);
        exporter.addSample(new Sample() {
            @Override
            public double takeSample() {
                return Matrix.norm(getCell("c1").getGeometry().getVelocity());
            }

            @Override
            public String getID() {
                return "velocity";
            }
        });

        defineExporter(exporter, "samples");
        defineExporter(new VACExporter(0.1), "vac");
        defineExporter(new VelocityExporter(0.1), "velocity");
        defineExporter(new MSDExporter(0.1), "msd");

    }

    int x = 0;
    public void prestep(){
        if(x++ == 0)
            World.pause(5000);

        getCell("c1").getBody().applyForce(new double[]{1, 0.0, 0.0});
        CapsularBody body = (CapsularBody) getCell("c1").getBody();

        if(x == 10000)
            Simbiotics.saveAndExit();
    }
}
