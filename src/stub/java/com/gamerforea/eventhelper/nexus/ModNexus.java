package com.gamerforea.eventhelper.nexus;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** Заглушка для клиентской сборки: настоящий EventHelper не требуется. */
@Retention(RetentionPolicy.RUNTIME)
public @interface ModNexus
{
	String name() default "";

	String uuid() default "";
}
