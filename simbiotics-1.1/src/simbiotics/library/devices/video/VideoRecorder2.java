/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.devices.video;


import simbiotics.plugs.base.Device;
import simbiotics.visualisation.graphics.render.GUIFrame;
import cx3dp.simulation.SimulationState;
import cx3dp.utilities.video.AVIOutputStream;
import cx3dp.utilities.video.AVIOutputStream.VideoFormat;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

public class VideoRecorder2 extends Device {

	/** Components **/
	private BufferedImage img;
	private AVIOutputStream out;
    private Graphics2D g;

    /** Options **/
    private VideoFormat format;
    private float quality;
    private Rectangle bounds;
    private String file;
    private int
			frame_rate,
			frame_interval,
			time_scale,
			start_cycle,
			stop_cycle;

	/** Constructor **/
	public VideoRecorder2(String file){
		this(file, 50);
	}
	public VideoRecorder2(String file, int frame_interval){
		this(file, 0, 5000, frame_interval);
	}
	public VideoRecorder2(String file, int start_cycle, int stop_cycle, int frame_interval){
		super("video_recorder");
		this.file = file;
		this.start_cycle = start_cycle;
		this.stop_cycle = stop_cycle;
		this.frame_interval = frame_interval;
		this.frame_rate = 30;
		this.time_scale = 1;
		this.quality = 1f;
		this.format = VideoFormat.RAW;
		this.bounds = GUIFrame.getCurrent().getDrawingDimension();
	}

	/** Initialise the VideoRecorder **/
	public void init(){
		start();
	}

	/** Run the video recorder **/
	public void run(){
		// get the current simulation cycle
		int simulation_cycle = SimulationState.getLocal().cycle_counter - 1;

		// if the current cycle is not a frame (based on frame interval) then exit the function
		if(simulation_cycle % frame_interval != 0) return;

		// paint the current simulation canvas to the file
		paint(GUIFrame.getCurrent());
	}

	/** Start recording **/
	public void start(){
		System.out.println("VideoRecorder().start() - " + file);


		// create a new file
		File file = new File(this.file);

		// create a new output stream to the file, in the selected format
		try{
			out = new AVIOutputStream(file, format);
		}catch(IOException e){
			e.printStackTrace(); }

		// set the compression quality, time_scale and framerate of the output stream
		out.setVideoCompressionQuality(getQuality());
		out.setTimeScale(time_scale);
		out.setFrameRate(frame_rate);

		// create a new buffered image to capture the application window
		img = new BufferedImage(bounds.width, bounds.height, BufferedImage.TYPE_INT_RGB);
		g = img.createGraphics();
		g.setBackground(Color.WHITE);
		g.clearRect(0, 0, img.getWidth(), img.getHeight());
	}

	/** Paint the frame **/
	public void paint(GUIFrame p){
		try{
			g.setColor(Color.white);
			g.fillRect(0, 0, img.getWidth(), img.getHeight());
			g.setColor(Color.black);

			boolean worked = false;
			while(!worked){
				worked = false;
				try{
					p.canvas.paint(g);
					worked = true;
				}catch(Exception e){
					System.out.println("VideoRecorder.paint() Error! Issue when painting the component.");
				}
			}
			
			img.flush();
			try{
				out.writeFrame(img);
				out.finish();
			}catch(IOException e){ e.printStackTrace(); }
		}catch(Exception e){}
	}

	/** Stop recording **/
	public void stop(){
		System.out.println("VideoRecorder().stop() - " + file);
		if(out == null)
			return;
		try{
			out.close();
		}catch(IOException e){
			e.printStackTrace();
		}
	}

	/** Getters and setters **/
	public float getQuality() {
		return quality;
	}
	public void setQuality(float quality) {
		this.quality = quality;
	}
	public void setBounds(int x, int y, int width, int height) {
		this.bounds = new Rectangle(x, y, width, height);
	}
	public Rectangle getBounds() {
		return bounds;
	}
	public void setFile(String file) {
		this.file = file;
	}
	public String getFile() {
		return file;
	}
	public void setFrameRate(int frameRate) {
		this.frame_rate = frameRate;
	}
	public int getFrameRate() {
		return frame_rate;
	}
	public void setTimeScale(int time_scale) {
		this.time_scale = time_scale;
	}
	public int getTimeScale() {
		return time_scale;
	}
}
