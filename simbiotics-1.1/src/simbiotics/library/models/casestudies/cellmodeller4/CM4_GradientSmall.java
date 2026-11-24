package simbiotics.library.models.casestudies.cellmodeller4;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.core.model.Model;
import simbiotics.core.boundaries.EnvironmentInterface;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.core.solvers.SolverManager;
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
import simbiotics.library.initial_conditions.InitialPopulationFromImage;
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
import simbiotics.utils.maths.Maths;

import java.awt.*;
import java.util.ArrayList;

/**
 * Created by jonny on 25/08/16.
 */
public class CM4_GradientSmall extends Model {

    public static void main(String[] args){
        initialise(CM4_GradientSmall.class);
    }

    public static double world_x = 100;
    public static double world_y = 50;
    public static double world_z = 100;
    public static double flux_rate = 0.01;
    public static double growth_rate = 0.15;
    public static double diffusion_rate = 1.0;
    public static double degradation_rate = 0.05;
    public static double stop_iteration = 10000;
    public static int node_depth = 5;

    public void build(){

        defineConstant("DIVISION_OFFSET", 0.0);

        SolverManager.setSolverActive("physics", false);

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
        StripeGRN grn = new StripeGRN();
        grn.p1 = 1;
        grn.p2 = 50;
        grn.p3 = 20;
        grn.p4 = 10;
        grn.p5 = 1000;
        defineCellBehaviour(grn, "receiver_grn");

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
        defineCellSpecies(new CellSpecies("receiver", new Color(219, 220, 128, 100), rod_body, "mitosis", "receiver_grn", "receiver_membrane"));
        defineInitialCondition(new InitialPopulationFromImage("receiver", "examples/snapshots/60_geometry_image.csv", true));

        // inducer source
        // set up the fluxes used for the chemostat
        ArrayList<ChemicalFlux> chemical_flux = new ArrayList<>();
        chemical_flux.add(new ChemicalFlux("30C6HSL", 10000));

        // set up the chemostat and bactostat devices with their respective fluxes
        Chemostat chemostat = new Chemostat(chemical_flux, new EnvironmentInterface(Axis.X, AxisFace.MIN));
        chemostat.active = false;
        //defineDevice(chemostat, "chemostat");
        defineDevice(new ChemicalSource(Maths.generateEmpty3DVector(), chemical_flux), "source");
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
    }
}
