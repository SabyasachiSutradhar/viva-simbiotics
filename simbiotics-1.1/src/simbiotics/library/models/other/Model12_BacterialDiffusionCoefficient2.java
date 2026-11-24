package simbiotics.library.models.other;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.MSD;
import simbiotics.library.exporters.sampler.samples.VAC;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.boundaries.CyclicalBoundary;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model12_BacterialDiffusionCoefficient2 extends Model {
    public static void main(String[] args){
        initialise(Model12_BacterialDiffusionCoefficient2.class);
    }

    public void build() {

        // define the world domain size to be 20x40x20 micrometers
        defineWorldSize(100, 100, 100);

        // define the world Z and X boundaries to be cyclical
        defineBoundary(Axis.X, new CyclicalBoundary());
        defineBoundary(Axis.Y, new CyclicalBoundary());
        defineBoundary(Axis.Z, new CyclicalBoundary());

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(0.0), new Brownian(4.9), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define two bacterial species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), new Sphere(0.9)));

        // define a population of the bacteria
        definePopulation("species_a", 1000);

        // define the data exporter for the velocity autocorrelation data
        Sampler sampler = new Sampler();
        sampler.addSample(new MSD());
        sampler.addSample(new VAC());
        defineExporter(sampler, "vac_data");
    }
}
