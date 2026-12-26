package com.ncsv.ncsvisualizer.client.render;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;

/**
 * Creates a {@link RenderLayer} that is backed by a custom render pipeline.
 *
 * <p>{@code RenderLayer.of(String, RenderSetup)} is package private in vanilla.
 * It is called reflectively so that the mod does not have to open up the
 * vanilla class with an access widener. The lookup happens once, when the
 * renderer is created.
 */
public final class NcsvRenderLayers {
	private static final Method FACTORY = findFactory();

	private NcsvRenderLayers() {
	}

	private static Method findFactory() {
		try {
			Method method = RenderLayer.class.getDeclaredMethod("of", String.class, RenderSetup.class);
			method.setAccessible(true);
			return method;
		} catch (ReflectiveOperationException | RuntimeException e) {
			throw new IllegalStateException("Could not access RenderLayer.of(String, RenderSetup)", e);
		}
	}

	/**
	 * Creates a render layer with the given name and setup.
	 */
	public static RenderLayer of(String name, RenderSetup setup) {
		try {
			return (RenderLayer) FACTORY.invoke(null, name, setup);
		} catch (IllegalAccessException e) {
			throw new IllegalStateException("Could not create the render layer " + name, e);
		} catch (InvocationTargetException e) {
			throw new IllegalStateException("Could not create the render layer " + name, e.getCause());
		}
	}
}
