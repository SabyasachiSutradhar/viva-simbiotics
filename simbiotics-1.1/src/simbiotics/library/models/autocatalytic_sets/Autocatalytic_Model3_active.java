package simbiotics.library.models.autocatalytic_sets;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.plugs.base.Species;
import simbiotics.plugs.base.States;
import simbiotics.core.model.World;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.metabolism.GillespieReactions;
import simbiotics.library.devices.video.Camera;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.AverageCellularState;
import simbiotics.library.exporters.sampler.samples.WorldTime;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.forces.Collisions;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.core.engine.Constants;
import simbiotics.library.structures.ComplexReaction;
import simbiotics.library.structures.Pair;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Autocatalytic_Model3_active extends Model {
    public static void main(String[] args) {
        initialise(Autocatalytic_Model3_active.class);
    }

    int n = 0;
    public void prestep(){
        if (n++ == 0)
            World.pause(20000);

        if (World.getInstance().getWorldTime() > 100){
            ((Camera)getDevice("camera")).stop();
            Simbiotics.saveAndExit();
        }
    }

    public void build() {

        Constants.defineConstant("TIME_STEP", 0.1);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 5.0);
        SimbioticsConfig.results_dir = "/home/jonny/university/casestudies/autocatalytic_sets/round1/diffusing_catalysts/";
        SimbioticsConfig.parallel = false;
        SimbioticsConfig.gui = true;
        String camera_file_path = "/home/jonny/university/casestudies/autocatalytic_sets/round1/diffusing_catalysts/test1.avi";
        String data_file_name = "test1";
        double diffusion_rate = 8.0;
        double degradation_rate = 0.0;
        double initial_quantity = 0;
        double reaction_rate = 0.000001;
        double reaction_rate_catalysed = 0.00001;
        int diffusion_grid_depth = 3;
        int population = 2000;
        double world_x = 100;
        double world_y = 10;
        double world_z = 100;
        double food_influx_rate = 600;
        double[] food_source_position_0 = new double[]{-30, 0, 0};
        double[] food_source_position_1 = new double[]{0, 0, -30};
        double[] food_source_position_01 = new double[]{30, 0, 0};
        double[] food_source_position_10 = new double[]{0, 0, 40};
        double[] food_source_position_11 = new double[]{0, 0, 0};
        double[] food_source_position_00 = new double[]{0, 0, 0};
        double data_sample_period = 0.1;
        double data_export_period = 0.1;
        int camera_frame_length = 10;
        boolean record = true;

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Collisions(), new Friction(2.0)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(diffusion_grid_depth));

        // define the chemical species
        defineChemicalSpecies(new Chemical("1", diffusion_rate, degradation_rate));
        defineChemicalSpecies(new Chemical("0", diffusion_rate, degradation_rate));
        defineChemicalSpecies(new Chemical("10", diffusion_rate, degradation_rate));
        defineChemicalSpecies(new Chemical("01", diffusion_rate, degradation_rate));
        defineChemicalSpecies(new Chemical("11", diffusion_rate, degradation_rate));
        defineChemicalSpecies(new Chemical("00", diffusion_rate, degradation_rate));
        defineChemicalSpecies(new Chemical("111", diffusion_rate, degradation_rate));
        defineChemicalSpecies(new Chemical("100", diffusion_rate, degradation_rate));
        defineChemicalSpecies(new Chemical("110", diffusion_rate, degradation_rate));
        defineChemicalSpecies(new Chemical("010", diffusion_rate, degradation_rate));
        defineChemicalSpecies(new Chemical("1010", diffusion_rate, degradation_rate));
        defineChemicalSpecies(new Chemical("11100", diffusion_rate, degradation_rate));
        defineChemicalSpecies(new Chemical("01111", diffusion_rate, degradation_rate));
        defineChemicalSpecies(new Chemical("00100", diffusion_rate, degradation_rate));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define the cell behaviour module which implements cell-adhesin functionality
        GillespieReactions reactions = new GillespieReactions();
        reactions.addAllSpecies(World.getInstance().getChemicalSpecies());

        // REACTION 1
        ComplexReaction reaction_1 = new ComplexReaction("reaction_1", reaction_rate);
        reaction_1.addReactant("111", 1);
        reaction_1.addReactant("00", 1);
        reaction_1.addProduct("11100", 1);

        ComplexReaction reaction_1_catalysed = new ComplexReaction("reaction_1_catalysed", reaction_rate_catalysed);
        reaction_1_catalysed.addReactant("111", 1);
        reaction_1_catalysed.addReactant("00", 1);
        reaction_1_catalysed.addReactant("0", 1);
        reaction_1_catalysed.addProduct("11100", 1);
        reaction_1_catalysed.addProduct("0", 1);

        // REACTION 2
        ComplexReaction reaction_2 = new ComplexReaction("reaction_2", reaction_rate);
        reaction_2.addReactant("1", 1);
        reaction_2.addReactant("11", 1);
        reaction_2.addProduct("111", 1);

        ComplexReaction reaction_2_catalysed = new ComplexReaction("reaction_2_catalysed", reaction_rate_catalysed);
        reaction_2_catalysed.addReactant("1", 1);
        reaction_2_catalysed.addReactant("11", 1);
        reaction_2_catalysed.addReactant("010", 1);
        reaction_2_catalysed.addProduct("111", 1);
        reaction_2_catalysed.addProduct("010", 1);

        // REACTION 3
        ComplexReaction reaction_3 = new ComplexReaction("reaction_3", reaction_rate);
        reaction_3.addReactant("10", 1);
        reaction_3.addReactant("0", 1);
        reaction_3.addProduct("100", 1);

        ComplexReaction reaction_3_catalysed = new ComplexReaction("reaction_3_catalysed", reaction_rate_catalysed);
        reaction_3_catalysed.addReactant("10", 1);
        reaction_3_catalysed.addReactant("0", 2);
        reaction_3_catalysed.addProduct("100", 1);
        reaction_3_catalysed.addProduct("0", 1);

        // REACTION 4
        ComplexReaction reaction_4 = new ComplexReaction("reaction_4", reaction_rate);
        reaction_4.addReactant("0", 1);
        reaction_4.addReactant("10", 1);
        reaction_4.addProduct("010", 1);

        ComplexReaction reaction_4_catalysed = new ComplexReaction("reaction_4_catalysed", reaction_rate_catalysed);
        reaction_4_catalysed.addReactant("0", 1);
        reaction_4_catalysed.addReactant("10", 1);
        reaction_4_catalysed.addReactant("11100", 1);
        reaction_4_catalysed.addProduct("010", 1);
        reaction_4_catalysed.addProduct("11100", 1);

        // REACTION 5
        ComplexReaction reaction_5 = new ComplexReaction("reaction_5", reaction_rate);
        reaction_5.addReactant("01", 1);
        reaction_5.addReactant("111", 1);
        reaction_5.addProduct("01111", 1);

        ComplexReaction reaction_5_catalysed = new ComplexReaction("reaction_5_catalysed", reaction_rate_catalysed);
        reaction_5_catalysed.addReactant("01", 1);
        reaction_5_catalysed.addReactant("111", 1);
        reaction_5_catalysed.addReactant("01111", 1);
        reaction_5_catalysed.addProduct("01111", 2);

        // REACTION 6
        ComplexReaction reaction_6 = new ComplexReaction("reaction_6", reaction_rate);
        reaction_6.addReactant("10", 1);
        reaction_6.addReactant("10", 1);
        reaction_6.addProduct("1010", 1);

        ComplexReaction reaction_6_catalysed = new ComplexReaction("reaction_6_catalysed", reaction_rate_catalysed);
        reaction_6_catalysed.addReactant("10", 1);
        reaction_6_catalysed.addReactant("10", 1);
        reaction_6_catalysed.addReactant("1010", 1);
        reaction_6_catalysed.addProduct("1010", 2);

        // REACTION 7
        ComplexReaction reaction_7 = new ComplexReaction("reaction_7", reaction_rate);
        reaction_7.addReactant("00", 1);
        reaction_7.addReactant("100", 1);
        reaction_7.addProduct("00100", 1);

        ComplexReaction reaction_7_catalysed = new ComplexReaction("reaction_7_catalysed", reaction_rate_catalysed);
        reaction_7_catalysed.addReactant("00", 1);
        reaction_7_catalysed.addReactant("100", 1);
        reaction_7_catalysed.addReactant("1010", 1);
        reaction_7_catalysed.addProduct("00100", 1);
        reaction_7_catalysed.addProduct("1010", 1);

        // REACTION 8
        ComplexReaction reaction_8 = new ComplexReaction("reaction_8", reaction_rate);
        reaction_8.addReactant("11", 1);
        reaction_8.addReactant("0", 1);
        reaction_8.addProduct("110", 1);

        ComplexReaction reaction_8_catalysed = new ComplexReaction("reaction_8_catalysed", reaction_rate_catalysed);
        reaction_8_catalysed.addReactant("11", 1);
        reaction_8_catalysed.addReactant("0", 1);
        reaction_8_catalysed.addReactant("1", 1);
        reaction_8_catalysed.addProduct("110", 1);
        reaction_8_catalysed.addProduct("1", 1);


        // ADD REACTIONS TO NETWORK, AND DEFINE AS A PROCESS/BEHAVIOUR
        reactions.addReaction(reaction_1);
        reactions.addReaction(reaction_1_catalysed);
        reactions.addReaction(reaction_2);
        reactions.addReaction(reaction_2_catalysed);
        reactions.addReaction(reaction_3);
        reactions.addReaction(reaction_3_catalysed);
        reactions.addReaction(reaction_4);
        reactions.addReaction(reaction_4_catalysed);
        reactions.addReaction(reaction_5);
        reactions.addReaction(reaction_5_catalysed);
        reactions.addReaction(reaction_6);
        reactions.addReaction(reaction_6_catalysed);
        reactions.addReaction(reaction_7);
        reactions.addReaction(reaction_7_catalysed);
        reactions.addReaction(reaction_8);
        reactions.addReaction(reaction_8_catalysed);
        defineCellBehaviour(reactions, "reactions");

        // DEFINE THE STATE VARIABLES THAT THE AGENT HAS, THEIR TYPE AND INITIAL VALUE
        States states = new States();
        states.add(new Species("1", "chemical", initial_quantity));
        states.add(new Species("0", "chemical", initial_quantity));
        states.add(new Species("10", "chemical", initial_quantity));
        states.add(new Species("01", "chemical", initial_quantity));
        states.add(new Species("11", "chemical", initial_quantity));
        states.add(new Species("00", "chemical", initial_quantity));
        states.add(new Species("111", "chemical", 0));
        states.add(new Species("100", "chemical", 0));
        states.add(new Species("110", "chemical", 0));
        states.add(new Species("010", "chemical", 0));
        states.add(new Species("1010", "chemical", 0));
        states.add(new Species("11100", "chemical", 0));
        states.add(new Species("01111", "chemical", 0));
        states.add(new Species("00100", "chemical", 0));

        // membrane transport
        Membrane membrane = new Membrane();
        membrane.addSubstanceTransport("1", "passive");
        membrane.addSubstanceTransport("0", "passive");
        membrane.addSubstanceTransport("10", "passive");
        membrane.addSubstanceTransport("01", "passive");
        membrane.addSubstanceTransport("11", "passive");
        membrane.addSubstanceTransport("00", "passive");
        membrane.addSubstanceTransport("00", "passive");
        membrane.addSubstanceTransport("111", "active", 1.0);
        membrane.addSubstanceTransport("100", "active", 1.0);
        membrane.addSubstanceTransport("110", "active", 1.0);
        membrane.addSubstanceTransport("010", "active", 1.0);
        membrane.addSubstanceTransport("11100", "active", 1.0);
        membrane.addSubstanceTransport("01111", "active", 1.0);
        membrane.addSubstanceTransport("00100", "active", 1.0);
        defineCellBehaviour(membrane, "membrane");

        // REACTION COLOURER
        ReactionReporter reporter = new ReactionReporter();
        reporter.addReactions(reactions.reactions.keySet());
        defineCellBehaviour(reporter, "reporter");

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), states, new Sphere(1.0), "membrane", "reactions", "reporter"));

        // define the cell populations
        definePopulation("species_a", population);
        //defineCellAtPosition("species_a", Maths.generateEmpty3DVector());


        // define chemical input to system
        defineChemicalInterface(new ChemicalSource(food_source_position_1, new ChemicalFlux("1", food_influx_rate)), "1_input");
        defineChemicalInterface(new ChemicalSource(food_source_position_0, new ChemicalFlux("0", food_influx_rate)), "0_input");
        defineChemicalInterface(new ChemicalSource(food_source_position_10, new ChemicalFlux("10", food_influx_rate)), "10_input");
        defineChemicalInterface(new ChemicalSource(food_source_position_11, new ChemicalFlux("11", food_influx_rate)), "11_input");
        defineChemicalInterface(new ChemicalSource(food_source_position_01, new ChemicalFlux("01", food_influx_rate)), "01_input");
        defineChemicalInterface(new ChemicalSource(food_source_position_00, new ChemicalFlux("00", food_influx_rate)), "00_input");

        // DATA COLLECTION
        Sampler sample_exporter = new Sampler(data_sample_period);
        sample_exporter.addSample(new AverageCellularState("1"));
        sample_exporter.addSample(new AverageCellularState("0"));
        sample_exporter.addSample(new AverageCellularState("10"));
        sample_exporter.addSample(new AverageCellularState("11"));
        sample_exporter.addSample(new AverageCellularState("01"));
        sample_exporter.addSample(new AverageCellularState("00"));
        sample_exporter.addSample(new AverageCellularState("111"));
        sample_exporter.addSample(new AverageCellularState("100"));
        sample_exporter.addSample(new AverageCellularState("110"));
        sample_exporter.addSample(new AverageCellularState("010"));
        sample_exporter.addSample(new AverageCellularState("1010"));
        sample_exporter.addSample(new AverageCellularState("11100"));
        sample_exporter.addSample(new AverageCellularState("01111"));
        sample_exporter.addSample(new AverageCellularState("00100"));
        defineExporter(sample_exporter, data_file_name);

        Sampler sample_exporter2 = new Sampler(data_sample_period);
        sample_exporter2.addSample(new WorldTime(), "time");
        sample_exporter2.addSample(new SubsetPopulation("purple"));
        sample_exporter2.addSample(new SubsetPopulation("red"));
        sample_exporter2.addSample(new SubsetPopulation("yellow"));
        sample_exporter2.addSample(new SubsetPopulation("blue"));
        sample_exporter2.addSample(new SubsetPopulation("green"));
        sample_exporter2.addSample(new SubsetPopulation("white"));
        defineExporter(sample_exporter2, data_file_name + "_population");

        defineSchedule(new ExportPeriodically(data_export_period), "export_periodically");


        if(record){
            Camera camera = new Camera(camera_file_path, camera_frame_length);
            camera.setFrameRate(30);
            defineDevice(camera, "camera");
        }
    }
}
