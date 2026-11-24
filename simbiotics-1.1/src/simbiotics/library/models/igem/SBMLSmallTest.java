package simbiotics.library.models.igem;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.reporter.Reporter;
import simbiotics.library.behaviour.sbml.SBMLModule;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.TotalChemicalQuantity;
import simbiotics.library.exporters.sampler.samples.TotalExtracellularChemicalQuantity;
import simbiotics.library.exporters.sampler.samples.TotalIntracellularChemicalQuantity;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.schedules.pipette.PipetteEvent;

import java.awt.*;

/**
 * Created by jonny on 25/08/16.
 */
public class SBMLSmallTest extends Model {

    public static void main(String[] args){
        initialise(SBMLSmallTest.class);
    }

    public void build(){
        SimbioticsConfig.parallel = false;

        defineWorldSize(100, 100, 100);
        definePhysics(new StandardPhysics());
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(3));
        defineChemicalSpecies(new Chemical("IPTG", 2, 0));
        defineChemicalSpecies(new Chemical("C12", 2, 0));
        defineChemicalSpecies(new Chemical("C4", 2, 0));

        Membrane membrane = new Membrane();
        membrane.addSubstanceTransport("IPTG", "passive");
        membrane.addSubstanceTransport("C12", "passive");
        membrane.addSubstanceTransport("C4", "passive");
        defineCellBehaviour(membrane, "membrane");

        defineCellBehaviour(new SBMLModule("data/igem_sbml/detector_cell.sbml", 1, 0.1), "sbml_detector");
        defineCellBehaviour(new SBMLModule("data/igem_sbml/processing_cell.sbml", 1, 0.1), "sbml_processing");
        defineCellBehaviour(new SBMLModule("data/igem_sbml/output_cell.sbml", 1, 0.1), "sbml_output");
        defineCellBehaviour(new Reporter(), "gfp_reporter");

        defineCellSpecies(new CellSpecies("detector", Color.RED, new Sphere(1.1), "membrane", "sbml_detector"));
        defineCellSpecies(new CellSpecies("processing", Color.BLUE, new Sphere(1.1), "membrane", "sbml_processing"));
        defineCellSpecies(new CellSpecies("output", Color.YELLOW, new Sphere(1.1), "membrane", "sbml_output", "gfp_reporter"));

        //defineChemicalInterface(new ChemicalSource(new double[]{0.0, 0.0, 0.0}, new Flux("IPTG", 1e-20)), "s1_source");
        defineCellAtPosition("detector", new double[]{0.0, 0.0, 0.0}, "c1");
        //defineCellAtPosition("processing", new double[]{2.0, 0.0, 0.0});
        //defineCellAtPosition("output", new double[]{4.0, 0.0, 0.0});

        defineSchedule(new PipetteEvent("IPTG", new double[]{0.0, 0.0, 0.0}, 5, 1e-20), "add_iptg");

        Sampler sampler = new Sampler(1.0);
        sampler.addSample(new TotalChemicalQuantity("GFP"));
        sampler.addSample(new TotalChemicalQuantity("IPTG"));
        sampler.addSample(new TotalChemicalQuantity("C12"));
        sampler.addSample(new TotalChemicalQuantity("C4"));
        
        sampler.addSample(new TotalExtracellularChemicalQuantity("GFP"), "GFP_extracellular");
        sampler.addSample(new TotalExtracellularChemicalQuantity("IPTG"), "IPTG_extracellular");
        sampler.addSample(new TotalExtracellularChemicalQuantity("C12"), "C12_extracellular");
        sampler.addSample(new TotalExtracellularChemicalQuantity("C4"), "C4_extracellular");
        
        sampler.addSample(new TotalIntracellularChemicalQuantity("GFP"), "GFP_intracellular");
        sampler.addSample(new TotalIntracellularChemicalQuantity("IPTG"), "IPTG_intracellular");
        sampler.addSample(new TotalIntracellularChemicalQuantity("C12"), "C12_intracellular");
        sampler.addSample(new TotalIntracellularChemicalQuantity("C4"), "C4_intracellular");
        defineExporter(sampler, "gfp_data");
        
        //int frame_interval = 10;
        //int frames_per_second = 3;
        //Camera camera = new Camera("/home/b6056018/Desktop/igem_video", frame_interval);
        //camera.setFrameRate(frames_per_second);
        //defineDevice(camera, "camera");*/
    }
}
