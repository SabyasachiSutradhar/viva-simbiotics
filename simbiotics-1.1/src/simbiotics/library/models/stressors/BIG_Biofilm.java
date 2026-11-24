package simbiotics.library.models.stressors;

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
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.exporters.imaging.GeometryImageExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.CellNumber;
import simbiotics.library.exporters.sampler.samples.ExecutionTime;
import simbiotics.library.exporters.sampler.samples.WorldTime;
import simbiotics.library.boundaries.CyclicalBoundary;
import simbiotics.library.boundaries.SolidBoundary;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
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
public class BIG_Biofilm extends Model {
    public static void main(String[] args){
        initialise(BIG_Biofilm.class);
    }

    public static double world_x = 200;
    public static double world_y = 50;
    public static double world_z = 200;
    public static double sample_period = 20;
    public static double gravity_constant = 0.5;
    public static double friction_constant = 1.0;
    public static double brownian_constant = 0.2;
    public static double growth_rate_a = 0.025;
    public static double growth_rate_b = 0.03;
    public static int initial_population_a = 100;
    public static int initial_population_b = 100;

    public void build(){

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);

        // define the world X and Z boundaries to be cyclical
        defineBoundary(Axis.X, new CyclicalBoundary());
        defineBoundary(Axis.Z, new CyclicalBoundary());

        //define the world Y boundaries to be solid, and the top substratum has a surface structure which interacts with species_a
        defineBoundary(Axis.Y, AxisFace.MIN, new SolidBoundary(new BoundaryData(new Pair("structures", new String[]{"environmental_structure"}))));

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(gravity_constant), new Brownian(brownian_constant), new Friction(friction_constant)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(0));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define the interactions which occur between adhesins
        defineInteraction(new SpecificInteraction("interaction1", new Pair("adhesin_a", "adhesin_a"), new SpringMechanism(40, 30)));
        defineInteraction(new SpecificInteraction("interaction2", new Pair("adhesin_a", "adhesin_b"), new SpringMechanism(60, 55)));

        // define the interaciton between species_a's adhesin, adhesin_a, and the environmental_structure
        defineInteraction(new SpecificInteraction("interaction4", new Pair("adhesin_a", "environmental_structure"), new SpringMechanism(100, 100)));

        // define the cell behaviour module which implements cell-adhesin functionality
        defineCellBehaviour(new CellAdhesion("adhesin_a"), "cell_adhesion", "aggregate_a");
        defineCellBehaviour(new CellAdhesion("adhesin_b"), "cell_adhesion", "aggregate_b");

        // define the cell growth modules
        defineCellBehaviour(new ConstantGrowth(growth_rate_a), "growth_a");
        defineCellBehaviour(new ConstantGrowth(growth_rate_b), "growth_b");

        defineCellBehaviour(new Mitosis(), "mitosis");
        defineMorphology(new CoccusMorphology(0.5), "sphere");

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), "sphere", "aggregate_a", "growth_a", "mitosis"));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), "sphere", "aggregate_b", "growth_b", "mitosis"));

        // define the cell populations
        definePopulation("species_a", initial_population_a);
        definePopulation("species_b", initial_population_b);

        Sampler sampler = new Sampler(sample_period);
        sampler.addSample(new ExecutionTime(), "exec_time");
        sampler.addSample(new WorldTime(), "world_time");
        sampler.addSample(new CellNumber("species_a"), "species_a");
        sampler.addSample(new CellNumber("species_b"), "species_b");
        defineExporter(sampler, "sample_data");

        defineExporter(new GeometryImageExporter(sample_period), "geometry_image");
        defineSchedule(new ExportPeriodically(sample_period), "export_periodically");
    }
   /* int n = 0;
    public void prestep(){
        if(n++ == 0){
            try{
                ParameterTemplateGenerator.writeParameterTemplate(this.getClass());
            }catch(IllegalAccessException e){
                e.printStackTrace();
            }
        }
    }*/
}
