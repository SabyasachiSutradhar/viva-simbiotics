/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.casestudies;

import simbiotics.core.objects.BindingSite;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.exporters.aggregation.AggregateExporter;
import simbiotics.library.exporters.aggregation.AggregateSizeExporter;
import simbiotics.library.exporters.aggregation.NonSpecificAggregateSizeExporter;
import simbiotics.library.exporters.imaging.PopulationImageExporter;
import simbiotics.library.exporters.optical_density.OD600Exporter;
import simbiotics.library.exporters.performance_monitoring.TimersExporter;
import simbiotics.library.exporters.physical_dynamics.InteractionExporter;
import simbiotics.library.exporters.physical_dynamics.MSDExporter;
import simbiotics.library.exporters.physical_dynamics.VACExporter;
import simbiotics.library.exporters.physical_dynamics.VelocityExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.structures.Pair;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.behaviour.aggregation.NonSpecific;
import simbiotics.library.morphologies.BranchingMorphology;
import simbiotics.library.morphologies.ChainedMorphology;
import simbiotics.library.structures.Position;
import simbiotics.library.devices.video.Camera;
import simbiotics.library.exporters.sampler.samples.ExecutionTime;
import simbiotics.library.exporters.sampler.samples.WorldTime;
import simbiotics.library.boundaries.CyclicalBoundary;
import simbiotics.library.physics.forces.*;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.ModularCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class GEOMETRIC_Mixed2D extends Model {
    public static void main(String[] args){
        initialise(GEOMETRIC_Mixed2D.class);
    }

    public void build() {

        double world_x = 40;
        double world_y = 182;
        double world_z = 40;
        SimbioticsConfig.results_dir = "/home/jonny/desktop/dental_study/GEOMETRIC_2D/";
        Constants.defineConstant("TIME_STEP", 0.001);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 80.0);
        Constants.defineConstant("SPAWN_BOUNDARY_MARGIN", 10.0);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);

        defineBoundary(Axis.X, new CyclicalBoundary());
        defineBoundary(Axis.Z, new CyclicalBoundary());

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Collisions(), new Gravity(0.1), new AngularBonds(3.0), new Interactions(), new Brownian(2.0), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new ModularCollisions());

        // define some binding sites, in this instance two tpyes of adhesin surface structures
        defineBindingSite(new BindingSite("adhesin_a"));
        defineBindingSite(new BindingSite("adhesin_b"));

        // define the interactions which occur between adhesins
        defineInteraction(new SpecificInteraction("interaction2", new Pair("adhesin_a", "adhesin_b"), new SpringMechanism(60, 20)));

        // define the cell behaviour module which implements cell-adhesin functionality
        defineCellBehaviour(new CellAdhesion("adhesin_a"), "aggregation", "aggregate_a");
        defineCellBehaviour(new CellAdhesion("adhesin_b"), "aggregation", "aggregate_b");

        NonSpecific non_specific_a = new NonSpecific();
        non_specific_a.p_adhesion = 100;
        non_specific_a.spring_constant = 22;
        non_specific_a.range_factor = 3.0;
        defineCellBehaviour(non_specific_a, "non_specific_a");

        NonSpecific non_specific_b = new NonSpecific();
        non_specific_b.p_adhesion = 100;
        non_specific_b.spring_constant = 26;
        non_specific_b.range_factor = 3.0;
        defineCellBehaviour(non_specific_b, "non_specific_b");

        // strep body
        ChainedMorphology strep_body = new ChainedMorphology();
        Sphere strep = new Sphere(0.5, Color.GREEN);
        strep_body.addGeometry(strep, new Double[]{0.0, 0.0, 0.0}, true);
        strep_body.addGeometry(strep, new Double[]{0.5, 0.0, 0.0});
        strep_body.addGeometry(strep, new Double[]{1.0, 0.0, 0.0});

        // actino body
        BranchingMorphology actino_body = new BranchingMorphology();
        Sphere actino = new Sphere(0.5, Color.RED);
        actino_body.addGeometry(actino, new Position(0.0, 0.0, 0.0), true);
        actino_body.addGeometry(actino, new Position(0.5, 0.0, 0.2), new Position(0.0, 0.0, 0.0));
        actino_body.addGeometry(actino, new Position(-0.5, 0.0, 0.2), new Position(0.0, 0.0, 0.0));
        actino_body.addGeometry(actino, new Position(-0.0, 0.0, -0.5), new Position(0.0, 0.0, 0.0));

        // define the cell species
        defineCellSpecies(new CellSpecies("strep1", new Color(70, 220, 15, 175), strep_body, "non_specific_a", "aggregate_a"));
        defineCellSpecies(new CellSpecies("actino1", new Color(216, 58, 58, 175), actino_body, "non_specific_b", "aggregate_b"));

        defineExporter(new OD600Exporter(10), "od_data");
        defineExporter(new NonSpecificAggregateSizeExporter(10), "aggregate_size_nonspecific_data");
        defineExporter(new TimersExporter(10), "timers_data");
        defineExporter(new MSDExporter(10), "msd_data");
        defineExporter(new VACExporter(10), "vac_data");
        defineExporter(new VelocityExporter(10), "velocity_data");
        defineExporter(new InteractionExporter(10), "bond_data");
        defineExporter(new AggregateSizeExporter(10), "aggregate_size_specific_data");
        defineExporter(new AggregateExporter(10), "aggregate_data");
        defineExporter(new PopulationImageExporter(600.0), "population_image");

        Sampler sample_exporter = new Sampler(10);
        sample_exporter.addSample(new WorldTime(), "world_time");
        sample_exporter.addSample(new ExecutionTime(), "simulation_time");
        defineExporter(sample_exporter, "sample_data");
        defineSchedule(new ExportPeriodically(10), "export_periodically");

        // define the cell populations
        //definePopulation("strep", 250);
       // definePopulation("actino", 250);
        definePopulationInCircleNoOverlaps(new Pair("actino1", 40), new Pair(world_x / 2.2, Maths.generateEmpty3DVector()), 3);
        definePopulationInCircleNoOverlaps(new Pair("strep1", 40), new Pair(world_x / 2.2, Maths.generateEmpty3DVector()), 3);

        Camera camera = new Camera(SimbioticsConfig.results_dir + "aggregation.avi", 100);
        camera.setFrameRate(15);
        defineDevice(camera, "camera");
    }

    int n = 0;

    public void prestep(){
        if(n++ == 0){
            World.pause(30000);
        }
        if(World.getInstance().getWorldTime() >= 750)
            Simbiotics.saveAndExit();
    }
}
