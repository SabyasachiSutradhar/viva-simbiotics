package simbiotics.library.models.pulse_generator.july.pulse.formation.core;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.initial_conditions.InitialPopulationFromImage;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.devices.chemicals.grid_samples.*;
import simbiotics.library.devices.chemicals.GridSampler;
import simbiotics.library.devices.video.Camera;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.AverageCellularState;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.models.pulse_generator.july.pulse.formation.GRNs.Fran_SenderGRN;
import simbiotics.library.models.pulse_generator.july.pulse.formation.GRNs.FORM_PatternThresholdGRN;
import simbiotics.library.models.pulse_generator.july.pulse.formation.GRNs.FORM_PulserGRNRelay;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.loader.CellLoader;
import simbiotics.core.engine.Constants;
import simbiotics.library.structures.Pair;
import simbiotics.utils.tools.token_processor.Fran_GeometryTokensToCell;

import java.awt.*;

/**
 * Created by jonny on 17/01/17.
 */
public class FORM_ColonyModel extends Model {
    public static void main(String[] args){
        initialise(FORM_ColonyModel.class);
    }

    double world_x = 200;
    double world_y = 1;
    double world_z = 200;
    double diameter = 1;
    double num_of_sender_rows = 3;
    double interval = 1;

    boolean pulse = true;
    public void build(){

        SimbioticsConfig.results_dir = "results/FORM/colony_pulse/";
        // CONSTANTS
        Constants.defineConstant("TIME_STEP", 0.1);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);

        SimbioticsConfig.parallel = true;
        SimbioticsConfig.scheduler = "multi_thread_simple";

        // ENVIRONMENT
        defineWorldSize(world_x, world_y, world_z);
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0)));
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(4));

        // CHEMICALS
        defineChemicalSpecies(new Chemical("S1", 0.02, pulse ? 0 : 1, Color.PINK));
        defineChemicalSpecies(new Chemical("S2", 0.002, 1, Color.BLUE));

        defineMorphology(new CoccusMorphology(0.5), "sphere");

        // SENDER
        defineCellBehaviour(new Fran_SenderGRN(), "sender_grn");
        Membrane sender_membrane = new Membrane();
        sender_membrane.addSubstanceTransport("S1", "passive");
        sender_membrane.addSubstanceTransport("S2", "passive");
        defineCellBehaviour(sender_membrane, "sender_membrane");
        defineCellSpecies(new CellSpecies("sender", Color.BLUE, "sphere", "sender_grn", "sender_membrane"));

        // PULSER
        defineCellBehaviour(pulse ? new FORM_PulserGRNRelay("S1") : new FORM_PatternThresholdGRN(), "pulser_grn");
        Membrane pulser_membrane = new Membrane();
        pulser_membrane.addSubstanceTransport("S1", "passive");
        pulser_membrane.addSubstanceTransport("S2", "passive");
        defineCellBehaviour(pulser_membrane, "pulser_membrane");
        defineCellSpecies(new CellSpecies("pulser", Color.RED, "sphere", "pulser_grn", "pulser_membrane"));

        // PULSER ROD double diameter = 1.0;
        Sphere sphere = new Sphere(diameter);
        sphere.setDensityByTargetMass(1.0);
        BacillusMorphology rod_morphology = new BacillusMorphology();
        rod_morphology.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        rod_morphology.addGeometry(sphere, new Double[]{1.0, 0.0, 0.0});
        Membrane pulser_membrane2 = new Membrane();
        pulser_membrane2.addSubstanceTransport("S1", "passive");
        pulser_membrane2.addSubstanceTransport("S2", "passive");
        defineCellBehaviour(pulser_membrane2, "pulser_membrane2");
        defineCellSpecies(new CellSpecies("pulser_rod", Color.RED, rod_morphology, "pulser_grn", "pulser_membrane2"));

        // INITIALISATION
        //defineMixed(10, 50);
       // defineStandard();
        CellLoader.token_processor = new Fran_GeometryTokensToCell();
       // definePopulation("pulser_rod", CellLoader.generatePopulation("/home/jonny/project/biofilm/visualisation_images/colony_of_rods_1.csv"));
        //definePopulation("pulser_rod", CellLoader.generatePopulation("/home/jonny/project/biofilm/results/colony_examples/2/3_geometry_image.csv"));
        defineInitialCondition(new InitialPopulationFromImage("pulser_rod", "/home/jonny/desktop/tmp/geometry_images/21_geometry_image.csv", true), "colony_image");
       // definePopulation("pulser_rod", CellLoader.generatePopulation("/home/jonny/project/biofilm/results/21_geometry_image.csv"));

        // CHEMICAL INPUT
        ChemicalSource chemical_source = new ChemicalSource(new double[]{0.0, 0.0, 0.0}, new ChemicalFlux("S1", 100));
        defineDevice(chemical_source, "S1_source");

        // ANALYSIS
        Sampler sampler = new Sampler(1);
        sampler.addSample(new AverageCellularState("geneLuxR"));
        sampler.addSample(new AverageCellularState("proteinLuxR"));
        sampler.addSample(new AverageCellularState("AHL"));
        sampler.addSample(new AverageCellularState("LuxRAHL"));
        sampler.addSample(new AverageCellularState("GFP"));
        sampler.addSample(new AverageCellularState("CI"));
        defineExporter(sampler, "sampler_data");

        // ANALYSIS
        GridSampler chemical_capturer = new GridSampler(10);
        iGridSample extracellular_chemical_sample = new GridExtracellularConc();
        iGridSample intracellular_chemical_sample = new GridIntracellularConc();
        iGridSample cellular_state_sample = new GridCellState("GFP");
        iGridSample positional = new GridPositionalSample("GFP");
        chemical_capturer.setFrameAxis(Axis.Y);
        chemical_capturer.addSample(extracellular_chemical_sample);
        chemical_capturer.addSample(intracellular_chemical_sample);
        chemical_capturer.addSample(cellular_state_sample);
        chemical_capturer.addSample(positional);
        chemical_capturer.includeExporterName(false);
        defineExporter(chemical_capturer, "chemicals");
        /*
        states.add(new Species("geneLuxR", "gene", 1.0));
        states.add(new Species("proteinLuxR", "protein", 0.0));
        states.add(new Species("AHL", "chemical_in", 0.0));
        states.add(new Species("LuxRAHL", "complex", 0.0));
        states.add(new Species("GFP", "protein", 0.0));
        states.add(new Species("CI", "protein", 0.0));
        */

        defineDevice(new Camera(SimbioticsConfig.results_dir+"pulse.avi", 10), "camera");
    }

    public void defineStandard(){
        defineSenders();
        definePulsers();
    }

    public void defineSenders(){
        double x = -world_x/2;
        double y = (-world_y/2) + diameter / 2;
        for(double i = 1; i <= num_of_sender_rows; i++)
            for(double z = -(world_z/2)+interval; z < (world_z/2); z += interval)
                defineCellAtPosition("sender", new double[]{x+(i*interval), y, z});
    }

    public void definePulsers(){
        double y = (-world_y/2) + diameter / 2;
        for(double z = (-world_z/2) + interval; z < (world_z/2); z += interval)
            for(double x = (-world_x/2) + (num_of_sender_rows * interval) + interval; x < (world_x/2); x += interval){
                double[] position = new double[]{x, y, z};
                defineCellAtPosition("pulser", position);
            }
    }

    public void fillSpaceWith(String species_id){
        double y = (-world_y/2) + diameter / 2;
        for(double z = (-world_z/2) + interval; z < (world_z/2); z += interval)
            for(double x = (-world_x/2) + interval; x < (world_x/2); x += interval){
                double[] position = new double[]{x, y, z};
                defineCellAtPosition("pulser", position);
            }

    }

    public void defineMixed(int senders, int pulsers){
        definePopulation("sender", senders);
        World.pause(1000);
        fillSpaceWith("pulser");
    }

    int n = 0;
    int x = 0;
    public void prestep(){
        if(n == 0){
            System.out.println("SAVED");
            this.saveToJSON("/home/jonny/project/biofilm/gui/fran_col.json");
            n++;
        }

    }



}
