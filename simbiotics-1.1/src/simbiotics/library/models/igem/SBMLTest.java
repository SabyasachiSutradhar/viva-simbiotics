package simbiotics.library.models.igem;

import java.awt.Color;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.core.model.Model;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.motility.RunTumble;
import simbiotics.library.behaviour.sbml.SBMLModule;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.TotalChemicalQuantity;
import simbiotics.library.exporters.sampler.samples.TotalExtracellularChemicalQuantity;
import simbiotics.library.exporters.sampler.samples.TotalIntracellularChemicalQuantity;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;

/**
 * Created by jonny on 25/08/16.
 */
public class SBMLTest extends Model {

    public static void main(String[] args){
        initialise(SBMLTest.class);
    }

    public void build(){
        defineWorldSize(100, 100, 100);
        definePhysics(new StandardPhysics(new Brownian(2.2), new Friction(2.0)));
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(3));
        defineChemicalSpecies(new Chemical("IPTG", 2000, 0));
        defineChemicalSpecies(new Chemical("C12", 2000, 0));
        defineChemicalSpecies(new Chemical("C4", 2000, 0));

        Membrane membrane = new Membrane();
        membrane.addSubstanceTransport("IPTG", "passive");
        membrane.addSubstanceTransport("C12", "passive");
        membrane.addSubstanceTransport("C4", "passive");
        defineCellBehaviour(membrane, "membrane");
        
        defineCellBehaviour(new SBMLModule("data/igem_sbml/detector_cell.sbml", 1, 0.1), "sbml_detector");
        defineCellBehaviour(new SBMLModule("data/igem_sbml/processing_cell.sbml", 1, 0.1), "sbml_processing");
        defineCellBehaviour(new SBMLModule("data/igem_sbml/output_cell.sbml", 1, 0.1), "sbml_output");

        defineCellBehaviour(new RunTumble(0.25, 0.35), "run_tumble");
        defineCellSpecies(new CellSpecies("detector", Color.RED, new Sphere(1.1), "run_tumble", "membrane", "sbml_detector"));
        defineCellSpecies(new CellSpecies("processing", Color.BLUE, new Sphere(1.1), "run_tumble", "membrane", "sbml_processing"));
        defineCellSpecies(new CellSpecies("output", Color.YELLOW, new Sphere(1.1), "run_tumble", "membrane", "sbml_output"));

        defineChemicalInterface(new ChemicalSource(new double[]{0.0, 0.0, 0.0}, new ChemicalFlux("IPTG", 500)), "s1_source");
        definePopulation("detector", 100);
        definePopulation("processing", 100);
        definePopulation("output", 100);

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
