package simbiotics.library.models._ding;

import simbiotics.core.objects.BindingSite;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.core.engine.Constants;
import simbiotics.library.structures.Pair;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Ding_LargeAggregation extends Model {
    public static void main(String[] args){
        initialise(Ding_LargeAggregation.class);
    }

    public void build() {

        SimbioticsConfig.results_dir = "results/ding_large/";

        Constants.defineConstant("SPACE_BETWEEN_CELLS", 1.0);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(120, 120, 120);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(0.3), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(0));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define some binding sites, in this instance two tpyes of adhesin surface structures
        defineBindingSite(new BindingSite("adhesin_a"));
        defineBindingSite(new BindingSite("adhesin_b"));

        // define the interactions which occur between adhesins
        defineInteraction(new SpecificInteraction("interaction1", new Pair("adhesin_a", "adhesin_a"), new SpringMechanism(40, 30)));
        defineInteraction(new SpecificInteraction("interaction2", new Pair("adhesin_a", "adhesin_b"), new SpringMechanism(60, 55)));
        defineInteraction(new SpecificInteraction("interaction3", new Pair("adhesin_b", "adhesin_b"), new SpringMechanism(100, 90)));

        // define the cell behaviour module which implements cell-adhesin functionality
        defineCellBehaviour(new CellAdhesion("adhesin_a"), "aggregation", "aggregate_a");
        defineCellBehaviour(new CellAdhesion("adhesin_b"), "aggregation", "aggregate_b");

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), new Sphere(0.6), "aggregate_a"));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), new Sphere(0.8), "aggregate_b"));

        // define the cell populations
        definePopulation("species_a", 5000);
        definePopulation("species_b", 5000);

        TimeSeriesSampler sampler = new TimeSeriesSampler(0.125);
        sampler.setEncoder(new DingEncoder());
        defineExporter(sampler, "coordinate_data");
    }
}
