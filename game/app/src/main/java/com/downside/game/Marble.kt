package com.downside.game

import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.PhysicsVelocityComponent
import com.pico.spatial.core.ecs.RigidBodyComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.Material
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.ecs.simulation.CollisionDetectionMode
import com.pico.spatial.core.ecs.simulation.CollisionFilter
import com.pico.spatial.core.ecs.simulation.CollisionGroup
import com.pico.spatial.core.ecs.simulation.MassProperties
import com.pico.spatial.core.ecs.simulation.RigidBodyMode
import com.pico.spatial.core.math.Vector3

const val HERO = 0.09f

/** A body that is already simulating cannot be moved, so every drop makes a new marble. */
fun marble(look: Material, at: Vector3, r: Float = HERO, touchesOthers: Boolean = false, push: Vector3 = Vector3.ZERO, held: Boolean = false): Entity =
    ModelEntity(MeshResource.createSphere(r), look).apply {
        setName(if (touchesOthers) "Spill" else "Marble")
        val mass = massOf(r)
        val i = 0.4f * mass * r * r
        components.set(
            RigidBodyComponent(MassProperties(mass, Vector3(i, i, i)), if (held) RigidBodyMode.KINEMATIC else RigidBodyMode.DYNAMIC).apply {
                collisionDetectionMode = CollisionDetectionMode.CONTINUOUS
                angularDamping = 2.5f
                linearDamping = 0.05f
            }
        )
        val hits = if (touchesOthers) ROOM_GROUP or MARBLE_GROUP else ROOM_GROUP
        components.set(
            CollisionComponent(
                collisionShape = listOf(ShapeResource.createSphere(r)),
                physicsMaterial = PhysicsMaterialResource(0.5f, 0.4f, 0.35f),
                collisionFilter = CollisionFilter(CollisionGroup(MARBLE_GROUP), CollisionGroup(hits))
            )
        )
        if (push.length() > 0.05f) components.set(PhysicsVelocityComponent(push, push * 6f))
        components[TransformComponent::class.java]!!.position = at
    }

val Entity.at: Vector3
    get() = components[TransformComponent::class.java]!!.position

/** Glass weighs about 2500 kg per cubic metre. */
fun massOf(r: Float) = 2500f * 4.19f * r * r * r

val Entity.mass: Float
    get() = massOf(HERO)
