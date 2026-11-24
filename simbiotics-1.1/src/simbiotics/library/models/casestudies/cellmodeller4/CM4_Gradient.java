package simbiotics.library.models.casestudies.cellmodeller4;

import simbiotics.library.agents.Cell;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.model.Model;
import simbiotics.core.boundaries.EnvironmentInterface;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.drawers.StateDrawer;
import simbiotics.library.behaviour.grn.examples.StripeGRN;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.behaviour.metabolism._testing.ConstantCapsularGrowth;
import simbiotics.library.behaviour.motility.RunTumble;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.devices.chemostat.Chemostat;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.*;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.forces.CollisionsCapsular;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.Interactions;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.library.structures.MembraneFlux;
import simbiotics.library.structures.Pair;

import java.awt.*;
import java.util.ArrayList;

/**
 * Created by jonny on 25/08/16.
 */
public class CM4_Gradient extends Model {

    public static void main(String[] args){
        initialise(CM4_Gradient.class);
    }

    public static double world_x = 50;
    public static double world_y = 50;
    public static double world_z = 50;
    public static double flux_rate = 0.01;
    public static double growth_rate = 0.15;
    public static double diffusion_rate = 0.5;
    public static double degradation_rate = 0.1;
    public static double stop_iteration = 10000;
    public static int node_depth = 4;

    public void build(){

        defineConstant("DIVISION_OFFSET", 0.0);

        // define the world rules
        defineWorldSize(world_x, world_y, world_z);
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new CollisionsCapsular(7), new Interactions(), new Friction(1.0)));
        //definePhysics(new StandardPhysics(new CollisionsCapsular(7), new Interactions(), new Friction(2.0)));
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(node_depth));

        // define chemicals
        defineChemicalSpecies(new Chemical("30C6HSL", diffusion_rate, degradation_rate));

        // cell behaviours
        defineCellBehaviour(new RunTumble(0.25, 0.35), "run_tumble");
       // defineCellBehaviour(new BoundaryDetectionGRNSender(), "sender_grn");
        defineCellBehaviour(new StripeGRN(), "receiver_grn");

        Membrane membrane2 = new Membrane();
        membrane2.membrane_fluxes.add(new MembraneFlux("30C6HSL", flux_rate, true, false, true));
        defineCellBehaviour(membrane2, "receiver_membrane");

        defineMorphology(new CoccusMorphology(), "sphere");

        // CELL BODY
        double diameter = 1.0;
        Sphere sphere = new Sphere(diameter);
        BacillusMorphology rod_body = new BacillusMorphology();
        rod_body.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        rod_body.addGeometry(sphere, new Double[]{1.0, 0.0, 0.0});

        // GROWTH
        ConstantCapsularGrowth growth = new ConstantCapsularGrowth(growth_rate);
        defineCellBehaviour(growth, "growth");
        defineCellBehaviour(new Mitosis(), "mitosis");

        // SPECIES DEFINITIONS
        //defineCellSpecies(new CellSpecies("sender", new Color(126, 143, 220, 100), rod_body, "growth", "mitosis", "sender_grn", "sender_membrane"));
        defineCellSpecies(new CellSpecies("receiver", new Color(219, 220, 128, 100), rod_body, "growth", "mitosis", "receiver_grn", "receiver_membrane"));

        // CELL POSITIONS
        defineCellAtPosition("sender", new double[]{-10.0, -(world_y/2) + diameter, 0.0});
        defineCellAtPosition("receiver", new double[]{10.0, -(world_y/2) + diameter, 0.0});

        // cell species
       // defineCellSpecies(new CellSpecies("sender", Color.BLACK, new States(), "sphere", "sender_grn", "sender_membrane", "run_tumble"));
       // defineCellSpecies(new CellSpecies("receiver", Color.BLACK, new States(), "sphere", "receiver_grn", "receiver_membrane", "run_tumble"));


        //defineInitialCondition(new InitialPopulation("sender", 250));
       // defineInitialCondition(new InitialPopulation("receiver", 250));

        // inducer source
        // set up the fluxes used for the chemostat
        ArrayList<ChemicalFlux> chemical_flux = new ArrayList<>();
        chemical_flux.add(new ChemicalFlux("30C6HSL", 1));

        // set up the chemostat and bactostat devices with their respective fluxes
        Chemostat chemostat = new Chemostat(chemical_flux, new EnvironmentInterface(Axis.X, AxisFace.MIN));
        chemostat.active = false;
        defineDevice(chemostat, "chemostat");
        //defineChemicalInterface(new ChemicalSource(new double[]{40.0, 40.0, 40.0}, new Flux("arabinose", 1)), "arabinose_source");
       // defineInitialCondition(new InitialChemicalQuantityEverywhere("arabinose", 10), "initial_arabinose");

        Sampler sampler = new Sampler(1.0);
        sampler.addSample(new TotalCellularState("30C6HSL"), "30C6HSL");
        sampler.addSample(new TotalCellularState("AiiA"), "AiiA");
        sampler.addSample(new TotalCellularState("LuxI"), "LuxI");
        sampler.addSample(new TotalCellularState("cI"), "cI");
        sampler.addSample(new TotalCellularState("R"), "R");
        sampler.addSample(new TotalCellularState("G"), "G");
        sampler.addSample(new TotalCellularState("B"), "B");
        sampler.addSample(new WorldTime(), "world_time");
        sampler.addSample(new TotalChemicalQuantity("30C6HSL"), "total_30C6HSL");
        sampler.addSample(new ExtracellularChemicalConcentration("30C6HSL"), "extra_30C6HSL");
        sampler.addSample(new TotalIntracellularChemicalQuantity("30C6HSL"), "intra_30C6HSL");
        defineExporter(sampler, "sampler");
        defineSchedule(new ExportPeriodically(1.0));

        defineDrawer(new StateDrawer("30C6HSL"));
    }
    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON("examples/models/6_ode_grn.json");
        }

        if(n == stop_iteration){
            for(iAgent cell : World.getInstance().getCellList())
                ((Cell)cell).removeCellModule("growth");
            getDevice("chemostat").setActive(true);
        }
    }
}
