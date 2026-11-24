/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.devices.video;


import simbiotics.visualisation.ui.GUIManager;
import simbiotics.visualisation.graphics.render.GUIFrame;
import cx3dp.utilities.video.AVIOutputStream;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

public class VideoRecorder {

    private BufferedImage img;
    private AVIOutputStream out;
    private Graphics2D graphics;

    // options
    private AVIOutputStream.VideoFormat format;
    private float quality;
    private Rectangle bounds;
    private String file;
    private int frame_rate;
    private int time_scale;

    /** Constructor - A video recorder outputting to a given file **/
    public VideoRecorder(String file){
        this.file = file;
        this.format = AVIOutputStream.VideoFormat.JPG;
        this.quality = 1f;
        this.bounds = GUIFrame.getCurrent().getDrawingDimension();
        this.frame_rate = 10;
        this.time_scale = 1;
    }
    public VideoRecorder(String file, String frame_id){
        this.file = file;
        this.format = AVIOutputStream.VideoFormat.JPG;
        this.quality = 1f;
        this.bounds = GUIManager.getInstance().getFrame(frame_id).getDrawingDimension();
        this.frame_rate = 10;
        this.time_scale = 1;
    }

    /** Start a recording **/
    public void start(){
        File file = new File(this.file);
        try{
            out = new AVIOutputStream(file, format);
        }catch(IOException e){
            e.printStackTrace();
        }

        out.setVideoCompressionQuality(getQuality());
        out.setTimeScale(time_scale);
        out.setFrameRate(frame_rate);
        img = new BufferedImage(bounds.width, bounds.height, BufferedImage.TYPE_INT_RGB);
        graphics = img.createGraphics();
        graphics.setBackground(Color.WHITE);
        graphics.clearRect(0, 0, img.getWidth(), img.getHeight());

    }

    /** Paint a frame of the recording **/
    public synchronized void paint(GUIFrame gui){
            graphics.setColor(Color.white);
            graphics.fillRect(0, 0, img.getWidth(), img.getHeight());
            graphics.setColor(Color.black);
            boolean worked = false;
            while(!worked){
                worked = false;
                try{
                    gui.canvas.paint(graphics);
                    worked = true;
                }catch(Exception e){
                    System.out.println("VideoRecoder.paint() Error when painting component");
                }
            }

            img.flush();
            try{
                out.writeFrame(img);
            }catch(IOException e){
                e.printStackTrace();
                System.out.println("VideoRecorder.paint() Error when writing frame! [file bigger than 4GB]");
                stop();
            }
    }

    /** Stop the recording **/
    public synchronized void stop(){
        System.out.println("VideoRecorder.stop() : Finishing recording [ " + file + " ]");
        if(out != null){
            try{
                out.finish();
                out.close();
                System.out.println("VideoRecorder.stop() : Success!");
            }catch(IOException e){
                e.printStackTrace();
            }
        }
    }

    /** Getters and setters **/
    public float getQuality(){
        return quality;
    }
    public void setQuality(float quality){
        this.quality = quality;
    }
    public void setBounds(int x, int y, int width, int height){
        this.bounds = new Rectangle(x, y, width, height);
    }
    public Rectangle getBounds(){
        return bounds;
    }
    public void setFile(String file){
        this.file = file;
    }
    public String getFile(){
        return file;
    }
    public void setFrameRate(int frame_rate){
        this.frame_rate = frame_rate;
    }
    public int getFrameRate(){
        return frame_rate;
    }
    public void setTimeScale(int time_scale){
        this.time_scale = time_scale;
    }
    public int getTimeScale(){
        return time_scale;
    }
    public void setFormat(AVIOutputStream.VideoFormat format){
        this.format = format;
    }
}
