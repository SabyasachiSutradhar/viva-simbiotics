package simbiotics.library.models.STRESS;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.model.Model;
import simbiotics.core.boundaries.BoundaryData;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.devices.chemicals.grid_samples.iGridSample;
import simbiotics.library.devices.chemicals.grid_samples.xGridActiveBiomass;
import simbiotics.library.devices.chemicals.GridSampler;
import simbiotics.library.exporters.imaging.GeometryImageExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.CellNumber;
import simbiotics.library.exporters.sampler.samples.ExecutionTime;
import simbiotics.library.exporters.sampler.samples.WorldTime;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.boundaries.CyclicalBoundary;
import simbiotics.library.boundaries.SolidBoundary;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StaticField;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.structures.Pair;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 *
 * [Model3_Biofilm]
 * Model description:
 *
 * In this model we create two species of bacteria which may form a primitive biofilm.
 * The green species may adhere to the bottom substratum to and form a microcolony, the red species may only adhere to the green species.
 * We start with a well mixed solution of planktonic cells.
 */
public class STRESS_Biofilm extends Model {
    public static void main(String[] args){
        initialise(STRESS_Biofilm.class);
    }

    public void build(){

        //SimbioticsConfig.results_dir = "results/STRESS/biofilm/";

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(800, 200, 800);

        // define the world X and Z boundaries to be cyclical
        defineBoundary(Axis.X, new CyclicalBoundary());
        defineBoundary(Axis.Z, new CyclicalBoundary());

        //define the world Y boundaries to be solid, and the top substratum has a surface structure which interacts with species_a
        defineBoundary(Axis.Y, AxisFace.MIN, new SolidBoundary(new BoundaryData(new Pair("structures", new String[]{"environmental_structure"}))));

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(0.5), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StaticField(4));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define the interactions which occur between adhesins
        defineInteraction(new SpecificInteraction("interaction1", new Pair("adhesin_a", "adhesin_a"), new SpringMechanism(40, 30)));
        defineInteraction(new SpecificInteraction("interaction2", new Pair("adhesin_a", "adhesin_b"), new SpringMechanism(60, 55)));

        // define the interaciton between species_a's adhesin, adhesin_a, and the environmental_structure
        defineInteraction(new SpecificInteraction("interaction4", new Pair("adhesin_a", "environmental_structure"), new SpringMechanism(100, 100)));

        // define the cell behaviour module which implements cell-adhesin functionality
        defineCellBehaviour(new CellAdhesion("adhesin_a"), "aggregation", "aggregate_a");
        defineCellBehaviour(new CellAdhesion("adhesin_b"), "aggregation", "aggregate_b");

        // define the cell growth modules
        defineCellBehaviour(new ConstantGrowth(0.002), "growth_a");
        defineCellBehaviour(new ConstantGrowth(0.003), "growth_b");

        defineCellBehaviour(new Mitosis(), "mitosis");

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), new Sphere(0.9), "aggregate_a", "growth_a", "mitosis"));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), new Sphere(1.2), "aggregate_b", "growth_b", "mitosis"));

        // define the cell populations
        definePopulation("species_a", 25);
        definePopulation("species_b", 25);

        // define data collection
        defineExporter(new GeometryImageExporter(20.0), "geometry_image");

        Sampler sampler = new Sampler(5.0);
        sampler.addSample(new WorldTime(), "world_time");
        sampler.addSample(new ExecutionTime(), "exec_time");
        sampler.addSample(new CellNumber("species_a"), "species_a");
        sampler.addSample(new CellNumber("species_b"), "species_b");;
        defineExporter(sampler, "samples");

        GridSampler biomass_sampler = new GridSampler(20.0);
        iGridSample biomass_sample = new xGridActiveBiomass();
        biomass_sampler.setFrameAxis(Axis.Y);
        biomass_sampler.addSample(biomass_sample);
        biomass_sampler.includeExporterName(false);
        defineExporter(biomass_sampler, "biomass");

        defineSchedule(new ExportPeriodically(5.0), "periodic_export");
    }
}
