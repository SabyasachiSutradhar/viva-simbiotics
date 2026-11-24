package simbiotics.examples;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.engine.Library;
import simbiotics.core.model.Model;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.exporters.optical_density.OD600Exporter;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.Collisions;
import simbiotics.library.physics.forces.DLVO;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model15_DLVO_population extends Model {
    public static void main(String[] args){
        initialise(Model15_DLVO_population.class);
    }

    public void build() {

        SimbioticsConfig.verlet_update = 20;

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(30, 30, 30);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new DLVO(), new Collisions(), new Friction(2), new Brownian(0.5)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define the morphology
        defineMorphology(new CoccusMorphology(0.5), "sphere");

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), "sphere"));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), "sphere"));

        // define the cell populations
        defineInitialCondition(new InitialPopulation("species_a", 50), "initial_a");
        defineInitialCondition(new InitialPopulation("species_b", 50), "initial_b");

        // collect optical density data of the same (1 sample per second)
        defineExporter(new OD600Exporter(1.0), "od_exporter");
    }

    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON(Library.getExamplesFileName(this.getClass()));
        }
    }
}
