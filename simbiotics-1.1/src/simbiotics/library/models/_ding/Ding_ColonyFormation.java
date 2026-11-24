package simbiotics.library.models._ding;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.model.Model;
import simbiotics.core.boundaries.BoundaryData;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.behaviour.motility.RunTumble;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.boundaries.CyclicalBoundary;
import simbiotics.library.boundaries.SolidBoundary;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.core.engine.Constants;
import simbiotics.library.structures.Pair;

import java.awt.*;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Created by jonny on 14/07/15.
 *
 * [Model3_Biofilm]
 * Model description:
 *
 * In this model we create two species of bacteria which may form a primitive biofilm.
 * The green species may adhere to the bottom substratum to and form a microcolony, the red species may only adhere to the green species.
 * We start with a well mixed solution of planktonic cells.
 */
public class Ding_ColonyFormation extends Model {
    public static void main(String[] args) {
        initialise(Ding_ColonyFormation.class);
    }

    public void build() {

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(40, 20, 40);

        // define the world X and Z boundaries to be cyclical
        defineBoundary(Axis.X, new CyclicalBoundary());
        defineBoundary(Axis.Z, new CyclicalBoundary());

        //define the world Y boundaries to be solid, and the top substratum has a surface structure which interacts with species_a
        defineBoundary(Axis.Y, AxisFace.MIN, new SolidBoundary(new BoundaryData(new Pair("structures", new String[]{"environmental_structure"}))));

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(1));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define the interactions which occur between adhesins
        defineInteraction(new SpecificInteraction("interaction1", new Pair("adhesin_a", "adhesin_a"), new SpringMechanism(40, 30)));
        defineInteraction(new SpecificInteraction("interaction2", new Pair("adhesin_a", "adhesin_b"), new SpringMechanism(60, 55)));

        // define the interaciton between species_a's adhesin, adhesin_a, and the environmental_structure
        defineInteraction(new SpecificInteraction("interaction4", new Pair("adhesin_a", "environmental_structure"), new SpringMechanism(100, 100)));

        // define the cell behaviour module which implements cell-adhesin functionality
        defineCellBehaviour(new CellAdhesion("adhesin_a"), "aggregation", "aggregate_a");
        defineCellBehaviour(new CellAdhesion("adhesin_b"), "aggregation", "aggregate_b");

        // define the cell growth modules
        defineCellBehaviour(new ConstantGrowth(0.02), "growth_a");
        defineCellBehaviour(new ConstantGrowth(0.03), "growth_b");

        defineCellBehaviour(new Mitosis(), "mitosis");

        defineCellBehaviour(new DingDifferentiation(), "mitosis");
        defineCellBehaviour(new RunTumble(0.25, 0.35), "run_tumble_a");
        defineCellBehaviour(new RunTumble(0.15, 0.45), "run_tumble_b");

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), new Sphere(0.9), "aggregate_a", "growth_a", "mitosis", "run_tumble_a"));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), new Sphere(1.1), "aggregate_b", "growth_b", "mitosis", "run_tumble_b"));

        // define the cell populations
        definePopulation("species_a", 25);
        definePopulation("species_b", 25);
    }

    public class DingDifferentiation extends Behaviour {


        public double growth_rate;
        public double deviation;
        public double delta_mass;

        /**
         * Constructor(s) and copy
         **/
        public DingDifferentiation() {
            this.behaviour_type = "ding_differentation";
            setActive(true);
        }

        public DingDifferentiation(double growth_rate) {
            this(growth_rate, Constants.get("DEFAULT_GROWTH_DEVIATION"));
        }

        public DingDifferentiation(double growth_rate, double deviation) {
            this();
            this.growth_rate = growth_rate;
            this.deviation = deviation;
        }

        public DingDifferentiation getCopy() {
            return new DingDifferentiation(growth_rate, deviation);
        }

        /**
         * Run this cell internal (store results for a synchronous update)
         **/
        public void run() {

        }

        /**
         * Update all of the cells synchronously
         **/
        public void apply() {

        }

        /**
         * Divide the internal on mitosis
         **/
        public iBehaviour divide(double volumeRatio, double[] dir) {
            return new DingDifferentiation();
        }

        @Override
        public void serialize(DataOutputStream os) throws IOException {

        }

        @Override
        public void deserialize(DataInputStream is) throws IOException {

        }
    }
}
