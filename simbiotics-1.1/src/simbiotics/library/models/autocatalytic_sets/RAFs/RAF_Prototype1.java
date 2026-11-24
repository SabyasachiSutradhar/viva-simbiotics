package simbiotics.library.models.autocatalytic_sets.RAFs;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.plugs.base.States;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.metabolism.GillespieReactions;
import simbiotics.library.devices.video.Camera;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.AverageCellularState;
import simbiotics.library.exporters.sampler.samples.WorldTime;
import simbiotics.library.models.autocatalytic_sets.SubsetPopulation;
import simbiotics.library.physics.forces.Collisions;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.core.engine.Constants;
import simbiotics.library.structures.ComplexReaction;
import simbiotics.library.structures.Pair;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class RAF_Prototype1 extends Model {
    public static void main(String[] args) {
        initialise(RAF_Prototype1.class);
    }

    int n = 0;
    public void prestep(){
        /*if (n++ == 0)
            World.pause(0);
*/
        if (World.getInstance().getWorldTime() > 100){
            ((Camera)getDevice("camera")).stop();
            Simbiotics.saveAndExit();
        }
    }

    public void build() {

        // settings
        Constants.defineConstant("TIME_STEP", 0.01);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 5.0);
        SimbioticsConfig.parallel = false;
        SimbioticsConfig.gui = true;

        // data collection
        SimbioticsConfig.results_dir = "/home/jonny/university/casestudies/autocatalytic_sets/round2/temp/";
        String data_file_name = "test3";
        double data_sample_period = 1;
        double data_export_period = 10;

        // camera
        String camera_file_path = SimbioticsConfig.results_dir+data_file_name;
        int camera_frame_length = 100;
        boolean record = true;

        // system variables
        double food_influx_rate = 300;
        double diffusion_rate = 10;
        double degradation_rate = 0.0;
        double reaction_rate = 0.00001;
        double reaction_rate_catalysed = 0.0001;
        int diffusion_grid_depth = 4;
        int population = 500;
        double world_x = 25;
        double world_y = 10;
        double world_z = 25;
        double threshold = 0.1;

        // initialisation
        double[] food_source_position_0 = new double[]{-10, 0, 0};
        double[] food_source_position_1 = new double[]{0, 0, -10};
        double[] food_source_position_01 = new double[]{10, 0, 0};
        double[] food_source_position_10 = new double[]{0, 0, 10};
        double[] food_source_position_11 = new double[]{0, 0, 0};
        double[] food_source_position_00 = new double[]{0, 0, 0};

        // create a world domain with basic processes
        defineWorldSize(world_x, world_y, world_z);
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Collisions(), new Friction(2.0)));
        defineCollisions(new StandardCollisions());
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
        GillespieReactions reactions = new GillespieReactions();
        reactions.addAllSpecies(World.getInstance().getChemicalSpecies());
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

        // membrane transport
        Membrane membrane = new Membrane();
        membrane.addSubstanceTransport("1", "passive");
        membrane.addSubstanceTransport("0", "passive");
        membrane.addSubstanceTransport("10", "passive");
        membrane.addSubstanceTransport("01", "passive");
        membrane.addSubstanceTransport("11", "passive");
        membrane.addSubstanceTransport("00", "passive");
        membrane.addSubstanceTransport("00", "passive");
        membrane.addSubstanceTransport("111", "passive");
        membrane.addSubstanceTransport("100", "passive");
        membrane.addSubstanceTransport("110", "passive");
        membrane.addSubstanceTransport("010", "passive");
        membrane.addSubstanceTransport("11100", "passive");
        membrane.addSubstanceTransport("01111", "passive");
        membrane.addSubstanceTransport("00100", "passive");
        defineCellBehaviour(membrane, "membrane");

        // REACTION REPORTER
        RAFReporter reporter = new RAFReporter(threshold);
        reporter.addReactions(reactions.reactions.keySet());
        defineCellBehaviour(reporter, "reporter");

        // DEFINE THE STATE VARIABLES THAT THE AGENT HAS
        States states = new States();
        states.loadAllAsChemicals(World.getInstance().getChemicalSpecies());

        defineMorphology(new CoccusMorphology(0.5), "sphere");

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), states, "sphere", "membrane", "reactions", "reporter"));

        // define the cell populations
        definePopulation("species_a", population);

        // define chemical input to system
        defineDevice(new ChemicalSource(food_source_position_1, new ChemicalFlux("1", food_influx_rate)), "1_input");
        defineDevice(new ChemicalSource(food_source_position_0, new ChemicalFlux("0", food_influx_rate)), "0_input");
        defineDevice(new ChemicalSource(food_source_position_10, new ChemicalFlux("10", food_influx_rate)), "10_input");
        defineDevice(new ChemicalSource(food_source_position_11, new ChemicalFlux("11", food_influx_rate)), "11_input");
        defineDevice(new ChemicalSource(food_source_position_01, new ChemicalFlux("01", food_influx_rate)), "01_input");
        defineDevice(new ChemicalSource(food_source_position_00, new ChemicalFlux("00", food_influx_rate)), "00_input");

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

        // CAMERA
      /*  if(record){
            Camera camera = new Camera(camera_file_path, camera_frame_length);
            camera.setFrameRate(30);
            defineDevice(camera, "camera");
        }*/
    }
}
