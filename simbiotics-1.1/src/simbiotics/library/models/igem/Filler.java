package simbiotics.library.models.igem;

import simbiotics.core.model.Model;
import simbiotics.core.model.World;

/**
 * Created by jonny on 11/10/17.
 */
public class Filler {

    public static void fillArea(Model model, Area area, Spacing spacing, String species){
        double[] mins = area.getMins();
        double[] maxs = area.getMaxs();

        for(double x = mins[0]; x < maxs[0]; x += spacing.intervals[0]){
            for(double y = mins[1]; y < maxs[1]; y += spacing.intervals[1]){
                for(double z = mins[2]; z < maxs[2]; z += spacing.intervals[2]){
                    double[] position = new double[]{x, y, z};
                    if(!World.getInstance().isInBounds(position))
                        continue;
                    model.defineCellAtPosition(species, position);
                }
            }
        }
    }
}
