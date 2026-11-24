package simbiotics.library.models.igem;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.core.model.Model;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.motility.RunTumble;
import simbiotics.library.behaviour.reporter.Reporter;
import simbiotics.library.behaviour.sbml.SBMLModule;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.TotalExtracellularChemicalQuantity;
import simbiotics.library.exporters.sampler.samples.TotalIntracellularChemicalQuantity;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.schedules.data_collection.ExportPeriodically;

import java.awt.*;

/**
 * Created by jonny on 25/08/16.
 */
public class iGEM_Model extends Model {

    public static void main(String[] args){
        initialise(iGEM_Model.class);
    }

    public void build(){
        defineWorldSize(50, 50, 50);
        definePhysics(new StandardPhysics(new Brownian(2.2), new Friction(2.0)));
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(3));
        defineChemicalSpecies(new Chemical("IPTG", 2000, 0));
        defineChemicalSpecies(new Chemical("C12", 2000, 0));
        defineChemicalSpecies(new Chemical("C4", 2000, 0));
        defineChemicalSpecies(new Chemical("sfGFP", 2000, 0));

        Membrane membrane = new Membrane();
        membrane.addSubstanceTransport("IPTG", "passive", 0.0001);
        membrane.addSubstanceTransport("C12", "passive", 0.1);
        membrane.addSubstanceTransport("C4", "passive", 0.1);
        defineCellBehaviour(membrane, "membrane");
        
        defineCellBehaviour(new SBMLModule("data/iGEM_Model_updated/IPTG_detector-dCell.sbml", 1, 0.1), "sbml_detector");
        defineCellBehaviour(new SBMLModule("data/iGEM_Model_updated/Blank_processing-pCell.sbml", 1, 0.1), "sbml_processing");
        defineCellBehaviour(new SBMLModule("data/iGEM_Model_updated/sfGFP_Reporter-rCell.sbml", 1, 0.1), "sbml_output");
        defineCellBehaviour(new Reporter("sfGFP", 1e26), "gfp_reporter");

        defineCellBehaviour(new RunTumble(0.25, 0.35), "run_tumble");
        defineCellSpecies(new CellSpecies("detector", Color.RED, new Sphere(1.1), "run_tumble", "membrane", "sbml_detector"));
        defineCellSpecies(new CellSpecies("processing", Color.BLUE, new Sphere(1.1), "run_tumble", "membrane", "sbml_processing"));
        defineCellSpecies(new CellSpecies("output", Color.YELLOW, new Sphere(1.1), "run_tumble", "membrane", "sbml_output", "gfp_reporter"));

        defineChemicalInterface(new ChemicalSource(new double[]{0.0, 0.0, 0.0}, new ChemicalFlux("IPTG", 500)), "s1_source");
        definePopulation("detector", 30);
        definePopulation("processing", 30);
        definePopulation("output", 30);
        
        //int frame_interval = 10;
        //int frames_per_second = 3;
        //Camera camera = new Camera("/igem_video", frame_interval);
        //camera.setFrameRate(frames_per_second);
        //defineDevice(camera, "camera");*/

        defineResultsDirectory("results/igem/");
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
}