package simbiotics.library.models.igem;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.reporter.Reporter;
import simbiotics.library.behaviour.sbml.SBMLModule;
import simbiotics.library.devices.video.Camera;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.TotalExtracellularChemicalQuantity;
import simbiotics.library.exporters.sampler.samples.TotalIntracellularChemicalQuantity;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.structures.Pair;

import java.awt.*;

/**
 * Created by jonny on 25/08/16.
 */
public class iGEM_FullOld extends Model {

    public enum Distribution {
        MIXED, STRIPES
    }

    //////////////////////////////////////////////////////////
    //////////            Parameters                //////////
    //////////////////////////////////////////////////////////

    public static Distribution distribution = Distribution.STRIPES;

    public static void main(String[] args){
        initialise(iGEM_FullOld.class);
    }

    public static boolean record = false;
    public static boolean export = true;

    public static boolean _3D = false;

    public static String results_directory = "results/iGEM/test1/";

    public static int grid_depth = 3;
    public static double world_x = 50;
    public static double world_y = 50;
    public static double world_z = 50;
    public static double brownian_constant = 0.0;
    public static double friction_constant = 2.0;

    public static double iptg_diffusion_coefficient = 2000;
    public static double iptg_degradation_coefficient = 0;
    public static double iptg_permeation_coefficient = 0.0001;

    public static double c12_diffusion_coefficient = 2000;
    public static double c12_degradation_coefficient = 0;
    public static double c12_permeation_coefficient = 0.1;

    public static double c4_diffusion_coefficient = 2000;
    public static double c4_degradation_coefficient = 0;
    public static double c4_permeation_coefficient = 0.1;

    public static double sbml_submodel_period = 1.0;
    public static double sbml_submodel_timestep = 0.1;

    public static double gfp_amplifier = 1e26;

    public static double[] source_position = new double[]{0.0, 0.0, 0.0};

    public static int num_of_detectors = 30;
    public static int num_of_processors = 30;
    public static int num_of_reporters = 30;



    //////////////////////////////////////////////////////////
    //////////       Build  the model               //////////
    //////////////////////////////////////////////////////////

    public void build(){

        // set the results directory
        defineResultsDirectory(results_directory);


        //////////////////////////////////////////////////////////
        //////////       Define the world setup         //////////
        //////////////////////////////////////////////////////////

        defineWorldSize(world_x, world_y, world_z);
        definePhysics(_3D ? new StandardPhysics(new Brownian(brownian_constant), new Friction(friction_constant)) : new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Brownian(brownian_constant), new Friction(friction_constant)));
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(grid_depth));



        //////////////////////////////////////////////////////////
        //////////       Define the chemicals           //////////
        //////////////////////////////////////////////////////////

        defineChemicalSpecies(new Chemical("IPTG", iptg_diffusion_coefficient, iptg_degradation_coefficient));
        defineChemicalSpecies(new Chemical("C12", c12_diffusion_coefficient, c12_degradation_coefficient));
        defineChemicalSpecies(new Chemical("C4", c4_diffusion_coefficient, c4_degradation_coefficient));
        defineChemicalSpecies(new Chemical("sfGFP"));
        defineChemicalInterface(new ChemicalSource(source_position, new ChemicalFlux("IPTG", 500)), "iptg_source");



        //////////////////////////////////////////////////////////
        //////////   Define the cell behaviour modules  //////////
        //////////////////////////////////////////////////////////

        Membrane membrane = new Membrane();
        membrane.addSubstanceTransport("IPTG", "passive", iptg_permeation_coefficient);
        membrane.addSubstanceTransport("C12", "passive", c12_permeation_coefficient);
        membrane.addSubstanceTransport("C4", "passive", c4_permeation_coefficient);
        defineCellBehaviour(membrane, "membrane");

        defineCellBehaviour(new SBMLModule("data/iGEM_Model_updated/IPTG_detector-dCell.sbml", sbml_submodel_period, sbml_submodel_timestep), "sbml_detector");
        defineCellBehaviour(new SBMLModule("data/iGEM_Model_updated/Blank_processing-pCell.sbml", sbml_submodel_period, sbml_submodel_timestep), "sbml_processing");
        defineCellBehaviour(new SBMLModule("data/iGEM_Model_updated/sfGFP_Reporter-rCell.sbml", sbml_submodel_period, sbml_submodel_timestep), "sbml_output");
        defineCellBehaviour(new Reporter("sfGFP", gfp_amplifier), "gfp_reporter");



        //////////////////////////////////////////////////////////
        //////////     Define the cell species          //////////
        //////////////////////////////////////////////////////////

        defineCellSpecies(new CellSpecies("detector", Color.RED, new Sphere(), "membrane", "sbml_detector"));
        defineCellSpecies(new CellSpecies("processing", Color.BLUE, new Sphere(), "membrane", "sbml_processing"));
        defineCellSpecies(new CellSpecies("reporter", Color.YELLOW, new Sphere(), "membrane", "sbml_output", "gfp_reporter"));



        //////////////////////////////////////////////////////////
        //////////     Define the cell populations      //////////
        //////////////////////////////////////////////////////////

        switch(distribution){
            case MIXED:
                definePopulation("detector", num_of_detectors);
                definePopulation("processing", num_of_processors);
                definePopulation("reporter", num_of_reporters);
                break;
            case STRIPES:
                Filler.fillArea(this, new Area(new double[]{-15.0, 0.0, 0.0}, new double[]{20.0, 0.0, 20.0}), new Spacing(new double[]{2.0, 1.0, 2.0}), "detector");
                Filler.fillArea(this, new Area(new double[]{5.0, 0.0, 0.0}, new double[]{20.0, 0.0, 20.0}), new Spacing(new double[]{2.0, 1.0, 2.0}), "processing");
                Filler.fillArea(this, new Area(new double[]{25.0, 0.0, 0.0}, new double[]{20.0, 0.0, 20.0}), new Spacing(new double[]{2.0, 1.0, 2.0}), "reporter");
                break;
        }



        //////////////////////////////////////////////////////////
        //////////       Data collection and camera     //////////
        //////////////////////////////////////////////////////////

        if(export){
            Sampler sampler = new Sampler(1.0);
            sampler.addSample(new TotalIntracellularChemicalQuantity("C4"), "intra_c4");
            sampler.addSample(new TotalIntracellularChemicalQuantity("C12"), "intra_c12");
            sampler.addSample(new TotalIntracellularChemicalQuantity("IPTG"), "intra_iptg");
            sampler.addSample(new TotalExtracellularChemicalQuantity("C4"), "extra_c4");
            sampler.addSample(new TotalExtracellularChemicalQuantity("C12"), "extra_c12");
            sampler.addSample(new TotalExtracellularChemicalQuantity("IPTG"), "extra_iptg");
            sampler.addSample(new TotalIntracellularChemicalQuantity("sfGFP"), "sfgfp");
            defineExporter(sampler, "sample_data");
            defineSchedule(new ExportPeriodically(1.0), "exporter");
        }

        if(record){
            int frame_interval = 10;
            int frames_per_second = 3;
            Camera camera = new Camera(SimbioticsConfig.results_dir + "test_vid", frame_interval);
            camera.setFrameRate(frames_per_second);
            defineDevice(camera, "camera");
        }

    }
}