package simbiotics.examples.casestudies.igem;

import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.general.CellularTrigger;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.motility.RunTumble;
import simbiotics.library.behaviour.reporter.Reporter;
import simbiotics.library.behaviour.sbml.SBMLModule;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.devices.video.Camera;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.*;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.links.triggers.actions.aNewBehaviour;
import simbiotics.library.models.igem.Area;
import simbiotics.library.models.igem.Filler;
import simbiotics.library.models.igem.Spacing;
import simbiotics.library.models.igem.iGEM_Full;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.schedules.pipette.PipetteEvent;
import simbiotics.library.structures.MembraneFlux;
import simbiotics.library.structures.Pair;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.utils.files.ParameterTemplateGenerator;
import simbiotics.utils.orientation.Axis;

import java.awt.*;

/**
 * Created by jonny on 25/08/16.
 */
public class Study_iGEM_DistributedBiosensor extends Model {

    public static void main(String[] args) throws IllegalAccessException {
        initialise(Study_iGEM_DistributedBiosensor.class);
    }

    int n = 0;
    public void prestep(){
        if(n++ == 0){
            try{
                ParameterTemplateGenerator.writeParameterTemplate(iGEM_Full.class);
            }catch(IllegalAccessException e){
                e.printStackTrace();
            }
            this.saveToJSON("/home/jonny/project/biofilm/examples/models/igem.json");
        }
    }

    public enum Distribution {
        MIXED, STRIPES, ROWS
    }

    //////////////////////////////////////////////////////////
    //////////            Parameters                //////////
    //////////////////////////////////////////////////////////

    // camera parameters
    public static boolean record = false;
    public static int frame_interval = 10;
    public static int frames_per_second = 3;
    public static double sample_period = 2.0;

    // data collection
    public static boolean export = true;
    public static String results_directory = "results/iGEM/test/";

    // world set up
    public static boolean _3D = true;
    public static double world_x = 30;
    public static double world_y = 30;
    public static double world_z = 30;

    // diffusion grid resolution
    public static int grid_depth = 3;

    // physical forces
    public static double brownian_constant = 0.0;
    public static double friction_constant = 2.0;

    // chemical properties
    public static double iptg_diffusion_coefficient = 40;
    public static double iptg_degradation_coefficient = 0.0001;
    public static double iptg_permeation_coefficient = 0.1;

    public static double c12_diffusion_coefficient = 40;
    public static double c12_degradation_coefficient = 0.0001;
    public static double c12_permeation_coefficient = 0.1;

    public static double c4_diffusion_coefficient = 40;
    public static double c4_degradation_coefficient = 0.0001;
    public static double c4_permeation_coefficient = 0.1;

    // simbiotics time step
    public static double simbiotics_timestep = 0.025;

    // sbml time step values
    public static double sbml_submodel_period = 1.0;
    public static double sbml_submodel_timestep = 0.1;

    // colour amplifier value (just for drawing the cells green)
    public static double gfp_amplifier = 1e26;

    // cell initial position mode
    public static Distribution distribution = Distribution.MIXED;

    // number of cells (only valid for 'distribution = Distribution.MIXED')
    public static int num_of_detectors = 50;
    public static int num_of_processors = 150;
    public static int num_of_reporters = 50;

    // rows of cells (only valid for 'distribution = Distribution.ROWS')
    public static int detector_rows = 5;
    public static int processor_rows = 0;
    public static int reporter_rows = 0;

    // pipetting IPTG
    public static double time_to_pipette = 0;
    public static double pipette_amount = 1e15;
    public static double pipette_x = 0.0;
    public static double pipette_y = 0.0;
    public static double pipette_z = 0.0;
    private double[] pipette_position = new double[]{pipette_x, pipette_y, pipette_z};



    //////////////////////////////////////////////////////////
    //////////       Build  the model               //////////
    //////////////////////////////////////////////////////////

    public void build(){

        SimbioticsConfig.duration = 150;
        SimbioticsConfig.view_height = 600;
        SimbioticsConfig.view_height = 600;

        // define the time step
        defineConstant("TIME_STEP", simbiotics_timestep);

        // set the results directory
        defineResultsDirectory(results_directory);


        //////////////////////////////////////////////////////////
        //////////       Define the world setup         //////////
        //////////////////////////////////////////////////////////

        defineWorldSize(world_x, world_y, world_z);
        definePhysics(
                _3D ?
                new StandardPhysics(new Brownian(brownian_constant), new Friction(friction_constant)) :
                new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Brownian(brownian_constant), new Friction(friction_constant))
        );
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(grid_depth));


        //////////////////////////////////////////////////////////
        //////////       Define the chemicals           //////////
        //////////////////////////////////////////////////////////

        defineChemicalSpecies(new Chemical("IPTG", iptg_diffusion_coefficient, iptg_degradation_coefficient));
        defineChemicalSpecies(new Chemical("C12", c12_diffusion_coefficient, c12_degradation_coefficient));
        defineChemicalSpecies(new Chemical("C4", c4_diffusion_coefficient, c4_degradation_coefficient));
        defineChemicalSpecies(new Chemical("sfGFP"));


        //////////////////////////////////////////////////////////
        //////////   Define the cell behaviour modules  //////////
        //////////////////////////////////////////////////////////

        Membrane membrane = new Membrane();
        membrane.membrane_fluxes.add(new MembraneFlux("IPTG", iptg_permeation_coefficient, true, false));
        membrane.membrane_fluxes.add(new MembraneFlux("C12", c12_permeation_coefficient, true, false));
        membrane.membrane_fluxes.add(new MembraneFlux("C4", c4_permeation_coefficient, true, false));
        defineCellBehaviour(membrane, "membrane");
        defineCellBehaviour(new SBMLModule("data/iGEM_Model_updated/IPTG_detector-dCell.sbml", sbml_submodel_period, sbml_submodel_timestep), "sbml_detector");
        defineCellBehaviour(new SBMLModule("data/iGEM_Model_updated/Blank_processing-pCell.sbml", sbml_submodel_period, sbml_submodel_timestep), "sbml_processor");
        defineCellBehaviour(new SBMLModule("data/iGEM_Model_updated/sfGFP_Reporter-rCell.sbml", sbml_submodel_period, sbml_submodel_timestep), "sbml_output");
        defineCellBehaviour(new Reporter("sfGFP", gfp_amplifier), "gfp_reporter");

        defineCellBehaviour(new RunTumble(), "run_tumble");
        defineAction(new aNewBehaviour("run_tumble"), "start_run_tumble");
        CellularTrigger trigger = new CellularTrigger();
        trigger.conditions = "intra_IPTG > 0.1";
        trigger.actions = "start_run_tumble";
        defineCellBehaviour(trigger, "trigger");

        //////////////////////////////////////////////////////////
        //////////     Define the cell species          //////////
        //////////////////////////////////////////////////////////

        defineMorphology(new CoccusMorphology(0.5), "sphere");
        defineCellSpecies(new CellSpecies("detector", Color.RED, "sphere", "membrane", "sbml_detector", "trigger"));
        defineCellSpecies(new CellSpecies("processor", Color.BLUE, "sphere", "membrane", "sbml_processor"));
        defineCellSpecies(new CellSpecies("reporter", Color.YELLOW,"sphere", "membrane", "sbml_output", "gfp_reporter"));


        //////////////////////////////////////////////////////////
        //////////     Define the cell populations      //////////
        //////////////////////////////////////////////////////////

        double x_interval = World.getInstance().getGridCellSize(Axis.X);
        double z_interval = World.getInstance().getGridCellSize(Axis.Z);
        double x_spacing = x_interval / 3;
        double z_spacing = z_interval / 3;
        Spacing spacing = new Spacing(new double[]{x_spacing, 1.0, z_spacing});

        double[] detector_area = new double[]{((detector_rows) * x_spacing) + x_spacing /2, 1.0, 50.0};
        double[] detector_area_center = new double[]{((-world_x/2) + detector_area[0]/2) - x_spacing/2, 0.0, z_spacing/2};
        Area detector_zone = new Area(detector_area_center, detector_area);
        double[] detector_max_bounds = detector_zone.getMaxs();

        double[] processor_area = new double[]{(processor_rows * x_spacing) - x_spacing/2, 1.0, 50.0};
        double[] processor_area_center = new double[]{(detector_max_bounds[0] + (processor_area[0]/2)) + (x_spacing/2), 0.0, z_spacing/2};
        Area processor_zone = new Area(processor_area_center, processor_area);
        double[] processor_max_bounds = processor_zone.getMaxs();

        double[] reporter_area = new double[]{(reporter_rows * x_spacing) - (x_spacing/2), 1.0, 50.0};
        double[] reporter_area_center = new double[]{(processor_max_bounds[0] + reporter_area[0]/2) + (x_spacing/2), 0.0, z_spacing/2};
        Area reporter_zone = new Area(reporter_area_center, reporter_area);

        switch(distribution){
            case MIXED:
                defineInitialCondition(new InitialPopulation("detector", num_of_detectors), "initial_detectors");
                defineInitialCondition(new InitialPopulation("processor", num_of_processors), "initial_processors");
                defineInitialCondition(new InitialPopulation("reporter", num_of_reporters), "initial_reporters");
                break;
            case STRIPES:
                Filler.fillArea(this, new Area(new double[]{-15.0, 0.0, 0.0}, new double[]{20.0, 0.0, 20.0}), new Spacing(new double[]{2.5, 1.0, 2.5}), "detector");
                Filler.fillArea(this, new Area(new double[]{5.0, 0.0, 0.0}, new double[]{20.0, 0.0, 20.0}), new Spacing(new double[]{2.5, 1.0, 2.5}), "processor");
                Filler.fillArea(this, new Area(new double[]{25.0, 0.0, 0.0}, new double[]{20.0, 0.0, 20.0}), new Spacing(new double[]{2.5, 1.0, 2.5}), "reporter");
                break;
            case ROWS:
                Filler.fillArea(this, detector_zone, spacing, "detector");
                Filler.fillArea(this, processor_zone, spacing, "processor");
                Filler.fillArea(this, reporter_zone, spacing, "reporter");
                break;
        }

        defineSchedule(new PipetteEvent("IPTG", pipette_position, time_to_pipette, pipette_amount), "pipette_iptg");

        //////////////////////////////////////////////////////////
        //////////       Data collection and camera     //////////
        //////////////////////////////////////////////////////////

        if(export){
            Sampler sampler = new Sampler(sample_period);
            sampler.addSample(new WorldTime(), "world_time");
            sampler.addSample(new ExecutionTime(), "execution_time");
            sampler.addSample(new CellNumber("detector"), "detector_count");
            sampler.addSample(new CellNumber("processor"), "processor_count");
            sampler.addSample(new CellNumber("reporter"), "reporter_count");
            sampler.addSample(new TotalIntracellularChemicalQuantity("C4"), "intra_c4");
            sampler.addSample(new TotalIntracellularChemicalQuantity("C12"), "intra_c12");
            sampler.addSample(new TotalIntracellularChemicalQuantity("IPTG"), "intra_iptg");
            sampler.addSample(new TotalExtracellularChemicalQuantity("C4"), "extra_c4");
            sampler.addSample(new TotalExtracellularChemicalQuantity("C12"), "extra_c12");
            sampler.addSample(new TotalExtracellularChemicalQuantity("IPTG"), "extra_iptg");

            sampler.addSample(new TotalIntracellularChemicalQuantity("IPTG_LacI"), "IPTG_LacI");
            sampler.addSample(new TotalIntracellularChemicalQuantity("sfGFP"), "sfgfp");
            sampler.addSample(new TotalIntracellularChemicalQuantity("LacI"), "LacI");
            sampler.addSample(new TotalIntracellularChemicalQuantity("LasI"), "LasI");
            sampler.addSample(new TotalIntracellularChemicalQuantity("LasI_DNA"), "LasI_DNA");
            sampler.addSample(new TotalIntracellularChemicalQuantity("LasI_DNA_LacI"), "LasI_DNA_LacI");
            sampler.addSample(new TotalIntracellularChemicalQuantity("LacI_DNA"), "LacI_DNA");
            sampler.addSample(new TotalIntracellularChemicalQuantity("RhlR_C4"), "RhlR_C4");
            sampler.addSample(new TotalIntracellularChemicalQuantity("RhlR"), "RhlR");
            sampler.addSample(new TotalIntracellularChemicalQuantity("RhlI"), "RhlI");
            sampler.addSample(new TotalIntracellularChemicalQuantity("RhlI_mRNA"), "RhlI_mRNA");
            sampler.addSample(new TotalIntracellularChemicalQuantity("LasR"), "LasR");
            sampler.addSample(new TotalIntracellularChemicalQuantity("LasR_C12"), "LasR_C12");

            defineExporter(sampler, "sample_data");
            defineSchedule(new ExportPeriodically(sample_period), "exporter");

            /*rGridMultiCapturerExporter image_exporter = new rGridMultiCapturerExporter(sample_period);
            image_exporter.addSample(new xGridExtracellularConc("IPTG"));
            image_exporter.addSample(new xGridExtracellularConc("C4"));
            image_exporter.addSample(new xGridExtracellularConc("C12"));

            image_exporter.addSample(new xGridIntracellularConc("IPTG"));
            image_exporter.addSample(new xGridIntracellularConc("C4"));
            image_exporter.addSample(new xGridIntracellularConc("C12"));
            image_exporter.addSample(new xGridIntracellularConc("sfGFP"));
            image_exporter.setFrameAxis(Axis.Y);
            defineExporter(image_exporter, "chemicals_exporter");*/
        }

        if(record){
            Camera camera = new Camera(SimbioticsConfig.results_dir + "test_vid", frame_interval);
            camera.setFrameRate(frames_per_second);
            defineDevice(camera, "camera");
        }
    }
}