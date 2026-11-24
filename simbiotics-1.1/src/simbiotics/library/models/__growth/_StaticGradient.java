/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.__growth;

import simbiotics.library.chemistry.Chemical;
import simbiotics.library.chemistry.ChemicalPool;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.library.devices.chemicals.Microsensor;
import simbiotics.library.exporters.chemicals.MicrosensorExporter;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;

/**
 * Created by jonny on 14/07/15.
 */
public class _StaticGradient extends Model {
    public static void main(String[] args){
        initialise(_StaticGradient.class);
    }

    public void build(){
        defineWorldSize(100, 100, 100);
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(0), new Brownian(0), new Friction(2)));
        defineDiffusion(new StandardDiffusion(3));
        defineCollisions(new StandardCollisions());
        defineChemicalSpecies(new Chemical("oxygen", 200, 0));
        defineChemicalInterface(new ChemicalPool(new double[]{0, 0, 0}, new ChemicalFlux("oxygen", 200)), "oxygen_secretor");
        Microsensor sampler = new Microsensor(Axis.X, Axis.Y);
        sampler.setCentrePoint(new double[]{0, 0, 0});
        sampler.setRadius(100);
        defineDevice(sampler, "substance_sampler");
        defineExporter(new MicrosensorExporter("/home/jonny/", "substance_sampler", "oxygen", 0.1), "substance_exporter");
    }
}
