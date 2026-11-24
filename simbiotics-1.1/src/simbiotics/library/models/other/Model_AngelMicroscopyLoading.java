package simbiotics.library.models.other;

import simbiotics.core.objects.BindingSite;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.model.Model;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.behaviour.aggregation.NonSpecific;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism._testing.ConstantCapsularGrowth;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.forces.CollisionsCapsular;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.Interactions;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.loader.MicroscopyLoader;
import simbiotics.core.engine.Constants;
import simbiotics.library.structures.Pair;
import simbiotics.utils.tools.token_processor.TokensToCellAngel;

import java.awt.*;

/**
 * Created by jonny on 25/08/16.
 */
public class Model_AngelMicroscopyLoading extends Model {

    public static void main(String[] args){
        initialise(Model_AngelMicroscopyLoading.class);
    }

    public void build(){

        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 10.0);

        defineWorldSize(200, 3, 200);
        definePhysics(new StandardPhysics(new CollisionsCapsular(7), new Interactions(), new Friction(2.0))); //new Gravity(5.0), new Brownian(4.0), new Friction(1.0)));
        defineDiffusion(new StandardDiffusion(1));
        defineCollisions(new StandardCollisions());

        defineBindingSite(new BindingSite("adhesin_sg"));
        defineBindingSite(new BindingSite("adhesin_am"));
        defineInteraction(new SpecificInteraction("adhesion_sg_am", new Pair("adhesin_sg", "adhesin_am"), new SpringMechanism(70, 100)));

        defineCellBehaviour(new CellAdhesion("adhesin_sg"), "adhesion", "aggregate_sg");
        defineCellBehaviour(new CellAdhesion("adhesin_am"), "adhesion", "aggregate_am");
        defineCellBehaviour(new NonSpecific(100, 3, 40), "non_specific", "non_specific_sg");
        defineCellBehaviour(new NonSpecific(100, 3, 60), "1non_specific", "non_specific_am");
        defineCellBehaviour(new ConstantGrowth(0.02), "growth");

        // CELL BODY
        BacillusMorphology rod_body = new BacillusMorphology();
        Sphere sphere = new Sphere(1.0);
        rod_body.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        rod_body.addGeometry(sphere, new Double[]{2.0, 0.0, 0.0});

        // GROWTH
        ConstantCapsularGrowth growth = new ConstantCapsularGrowth(0.0);
        defineCellBehaviour(growth, "growth");

        // SPECIES DEFINITIONS
        defineCellSpecies(new CellSpecies("my_cell", new Color(119, 140, 220, 255), rod_body, "growth"));

        defineCellSpecies(new CellSpecies("sg", new Color(70, 220, 15, 175), new Sphere(1.0), "aggregate_sg", "non_specific_sg", "growth"));
        defineCellSpecies(new CellSpecies("am", new Color(216, 24, 29, 175), new Sphere(1.0), "aggregate_am", "non_specific_am", "growth"));

        definePopulation("my_cell", MicroscopyLoader.generatePopulation("/home/jonny/downloads/2113.csv", 1, new double[]{1024, 1, 51}, new double[]{102, 1, 5}, new double[]{50, 0, -120}, new TokensToCellAngel()));

    }
}
